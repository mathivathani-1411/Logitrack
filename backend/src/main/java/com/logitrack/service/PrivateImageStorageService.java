package com.logitrack.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.util.Iterator;
import java.util.UUID;

@Service
public class PrivateImageStorageService {
    private final Path root;

    public PrivateImageStorageService(
        @Value("${app.upload.directory:${user.home}/.logitrack/uploads}") String directory
    ) {
        root = Paths.get(directory).toAbsolutePath().normalize();
    }

    public StoredImage store(MultipartFile file, String category, long maxBytes) throws IOException {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("An image file is required");
        if (file.getSize() > maxBytes) throw new IllegalArgumentException("Image exceeds the allowed size");

        String contentType = detectImageType(file);
        String extension = contentType.equals("image/png") ? ".png" : ".jpg";
        String key = category + "/" + UUID.randomUUID() + extension;
        Path destination = resolve(key);
        Files.createDirectories(destination.getParent());
        try {
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, destination);
            }
        } catch (IOException | RuntimeException ex) {
            Files.deleteIfExists(destination);
            throw ex;
        }
        return new StoredImage(key, contentType);
    }

    public byte[] read(String key) throws IOException {
        return Files.readAllBytes(resolve(key));
    }

    public void delete(String key) throws IOException {
        if (key != null) Files.deleteIfExists(resolve(key));
    }

    private Path resolve(String key) {
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root)) throw new IllegalArgumentException("Invalid stored image reference");
        return path;
    }

    private String detectImageType(MultipartFile file) throws IOException {
        String suppliedType = file.getContentType();
        if (!"image/png".equalsIgnoreCase(suppliedType) && !"image/jpeg".equalsIgnoreCase(suppliedType)) {
            throw new IllegalArgumentException("Only JPEG and PNG images are accepted");
        }
        try (InputStream input = file.getInputStream(); ImageInputStream image = ImageIO.createImageInputStream(input)) {
            if (image == null) throw new IllegalArgumentException("Invalid image file");
            Iterator<ImageReader> readers = ImageIO.getImageReaders(image);
            if (!readers.hasNext()) throw new IllegalArgumentException("Invalid image file");
            ImageReader reader = readers.next();
            try {
                reader.setInput(image, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                String format = reader.getFormatName();
                boolean png = "png".equalsIgnoreCase(format);
                boolean jpeg = "jpeg".equalsIgnoreCase(format) || "jpg".equalsIgnoreCase(format);
                if (width < 1 || height < 1 || width > 8000 || height > 8000 || (long) width * height > 25_000_000L
                    || (png && !"image/png".equalsIgnoreCase(suppliedType))
                    || (jpeg && !"image/jpeg".equalsIgnoreCase(suppliedType))
                    || (!png && !jpeg)) {
                    throw new IllegalArgumentException("Image format or dimensions are not allowed");
                }
                return png ? "image/png" : "image/jpeg";
            } finally {
                reader.dispose();
            }
        }
    }

    public record StoredImage(String key, String contentType) {}
}
