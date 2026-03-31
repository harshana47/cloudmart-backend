package com.example.productservice.service;

import com.google.cloud.storage.Blob;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageOptions;
import com.example.productservice.entity.Product;
import com.example.productservice.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

@Service
public class ProductService {
    private static final String GCS_FILENAME_PREFIX = "gcs--";

    private final ProductRepository productRepository;
    private final Path uploadDirectory;
    private final Path legacyUploadDirectory;
    private final Storage storage;
    private final String gcsBucketName;
    private final String gcsUploadPrefix;

    public ProductService(
            ProductRepository productRepository,
            @Value("${app.storage.gcs.bucket-name:}") String gcsBucketName,
            @Value("${app.storage.gcs.project-id:}") String gcsProjectId,
            @Value("${app.storage.gcs.upload-prefix:products}") String gcsUploadPrefix
    ) {
        this.productRepository = productRepository;
        this.legacyUploadDirectory = resolveWorkingDirectoryUploadDirectory();
        this.uploadDirectory = resolvePreferredUploadDirectory(legacyUploadDirectory);
        this.gcsBucketName = StringUtils.hasText(gcsBucketName) ? gcsBucketName.trim() : "";
        this.gcsUploadPrefix = StringUtils.hasText(gcsUploadPrefix) ? sanitizeObjectPrefix(gcsUploadPrefix) : "products";
        this.storage = createStorageClient(gcsProjectId);
    }

    public List<Product> findAll() {
        return productRepository.findAll();
    }

    public Product findById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found: " + id));
    }

    public Product save(Product product) {
        return productRepository.save(product);
    }

    public void delete(Long id) {
        productRepository.deleteById(id);
    }

    public Product uploadImage(Long id, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File is required");
        }

        Product product = findById(id);
        String storedFilename = storeImage(file);
        product.setImageUrl("/api/products/images/" + storedFilename);
        return productRepository.save(product);
    }

    public Resource loadImage(String filename) {
        try {
            if (isGcsObjectReference(filename)) {
                return loadImageFromGcs(filename.substring(GCS_FILENAME_PREFIX.length()));
            }

            Path imagePath = resolveExistingImagePath(filename);

            if (imagePath == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image not found: " + filename);
            }

            return new UrlResource(imagePath.toUri());
        } catch (MalformedURLException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not read image: " + filename, ex);
        }
    }

    private String storeImage(MultipartFile file) {
        if (isGcsEnabled()) {
            return storeImageInGcs(file);
        }

        try {
            Files.createDirectories(uploadDirectory);

            String originalFilename = StringUtils.cleanPath(file.getOriginalFilename());
            String extension = getFileExtension(originalFilename);
            String storedFilename = UUID.randomUUID() + extension;

            Files.copy(
                    file.getInputStream(),
                    uploadDirectory.resolve(storedFilename),
                    StandardCopyOption.REPLACE_EXISTING
            );

            return storedFilename;
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not store image file", ex);
        }
    }

    private String storeImageInGcs(MultipartFile file) {
        try {
            String originalFilename = StringUtils.cleanPath(file.getOriginalFilename());
            String extension = getFileExtension(originalFilename);
            String objectName = gcsUploadPrefix + "-" + UUID.randomUUID() + extension;

            BlobInfo blobInfo = BlobInfo.newBuilder(BlobId.of(gcsBucketName, objectName))
                    .setContentType(resolveContentType(file, extension))
                    .build();

            storage.create(blobInfo, file.getBytes());
            return GCS_FILENAME_PREFIX + objectName;
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not upload image to Google Cloud Storage", ex);
        }
    }

    private Resource loadImageFromGcs(String objectName) {
        Blob blob = storage.get(BlobId.of(gcsBucketName, objectName));

        if (blob == null || !blob.exists()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image not found: " + objectName);
        }

        return new NamedByteArrayResource(blob.getContent(), objectName);
    }

    private Path resolvePreferredUploadDirectory(Path workingDirectoryUploadDirectory) {
        String cloudmartHome = System.getenv("CLOUDMART_HOME");
        if (StringUtils.hasText(cloudmartHome)) {
            return Paths.get(cloudmartHome, "product-service", "uploads", "products")
                    .toAbsolutePath()
                    .normalize();
        }

        Path workingDirectory = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
        Path nestedModuleDirectory = workingDirectory.resolve("product-service");
        if (Files.isDirectory(nestedModuleDirectory)) {
            return nestedModuleDirectory.resolve("uploads").resolve("products").normalize();
        }

        return workingDirectoryUploadDirectory;
    }

    private Path resolveWorkingDirectoryUploadDirectory() {
        return Paths.get(System.getProperty("user.dir"), "uploads", "products")
                .toAbsolutePath()
                .normalize();
    }

    private Path resolveExistingImagePath(String filename) {
        Path primaryPath = resolveImagePath(uploadDirectory, filename);
        if (Files.exists(primaryPath) && Files.isReadable(primaryPath)) {
            return primaryPath;
        }

        if (!legacyUploadDirectory.equals(uploadDirectory)) {
            Path legacyPath = resolveImagePath(legacyUploadDirectory, filename);
            if (Files.exists(legacyPath) && Files.isReadable(legacyPath)) {
                return legacyPath;
            }
        }

        return null;
    }

    private Path resolveImagePath(Path directory, String filename) {
        Path imagePath = directory.resolve(filename).normalize();

        if (!imagePath.startsWith(directory)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid image path");
        }

        return imagePath;
    }

    private String getFileExtension(String filename) {
        int extensionIndex = filename.lastIndexOf('.');
        if (extensionIndex < 0) {
            return "";
        }
        return filename.substring(extensionIndex);
    }

    private Storage createStorageClient(String gcsProjectId) {
        if (!StringUtils.hasText(gcsBucketName)) {
            return null;
        }

        try {
            StorageOptions.Builder builder = StorageOptions.newBuilder();

            if (StringUtils.hasText(gcsProjectId)) {
                builder.setProjectId(gcsProjectId.trim());
            }

            return builder.build().getService();
        } catch (Exception ex) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not create Google Cloud Storage client. Check service account credentials and project settings.",
                    ex
            );
        }
    }

    private boolean isGcsEnabled() {
        return storage != null && StringUtils.hasText(gcsBucketName);
    }

    private boolean isGcsObjectReference(String filename) {
        return filename != null && filename.startsWith(GCS_FILENAME_PREFIX);
    }

    private String sanitizeObjectPrefix(String prefix) {
        return prefix.trim()
                .replace('\\', '-')
                .replace('/', '-')
                .replaceAll("[^a-zA-Z0-9._-]", "-");
    }

    private String resolveContentType(MultipartFile file, String extension) {
        if (StringUtils.hasText(file.getContentType())) {
            return file.getContentType();
        }

        return switch (extension.toLowerCase()) {
            case ".png" -> "image/png";
            case ".gif" -> "image/gif";
            case ".webp" -> "image/webp";
            case ".jpg", ".jpeg" -> "image/jpeg";
            default -> "application/octet-stream";
        };
    }

    private static final class NamedByteArrayResource extends ByteArrayResource {
        private final String filename;

        private NamedByteArrayResource(byte[] byteArray, String filename) {
            super(byteArray);
            this.filename = filename;
        }

        @Override
        public String getFilename() {
            return filename;
        }
    }
}
