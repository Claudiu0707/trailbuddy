package ro.trailbuddy.service;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ro.trailbuddy.config.ApiException;
import ro.trailbuddy.config.AppProperties;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Images on local disk under random names. The type comes from the content, never from the client. */
@Service
public class StorageService {
    private final Path root;

    public StorageService(AppProperties properties) {
        this.root = Path.of(properties.uploadDir()).toAbsolutePath().normalize();
    }

    public Path root() {
        return root;
    }

    /** @return the public path, e.g. {@code /uploads/<uuid>.jpg} */
    public String storeImage(MultipartFile file) {
        try {
            byte[] content = file.getBytes();
            String extension = extension(content);
            if (extension == null) {
                throw ApiException.badRequest("UNSUPPORTED_IMAGE", "Please upload a JPEG, PNG or WebP image");
            }
            Files.createDirectories(root);
            String name = UUID.randomUUID() + "." + extension;
            Files.write(root.resolve(name), content);
            return "/uploads/" + name;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String extension(byte[] b) {
        if (b.length < 12) {
            return null;
        }
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "png";
        }
        String riff = new String(b, 0, 4, StandardCharsets.US_ASCII);
        String webp = new String(b, 8, 4, StandardCharsets.US_ASCII);
        return riff.equals("RIFF") && webp.equals("WEBP") ? "webp" : null;
    }
}
