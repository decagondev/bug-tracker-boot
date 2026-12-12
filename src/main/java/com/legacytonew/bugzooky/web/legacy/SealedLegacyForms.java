package com.legacytonew.bugzooky.web.legacy;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import com.legacytonew.bugzooky.web.mvc.LegacyForms;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.util.WebUtils;

/**
 * {@link LegacyForms} without Stripes (W4.S2). The forms keep the fields and addresses the Stripes pages
 * had: {@code _sourcePage} and {@code __fp} are sealed (AES-GCM under the app's form key) so a page is the
 * only thing that can have written them, as Stripes' encrypted values were; a confirmation kept for a
 * redirect waits in the session under a number the redirect carries as {@code __fsk}, as Stripes' flash
 * scope did; and uploads are read by Spring's multipart support.
 */
@Component
public class SealedLegacyForms implements LegacyForms {

    static final String SOURCE_PAGE = "_sourcePage";
    static final String FLASH_KEY = "__fsk";
    static final String FLASH = SealedLegacyForms.class.getName() + ".flash";
    /** What Stripes wrote after each of a form's field names in {@code __fp} ({@code HtmlUtil.combineValues}). */
    static final String FIELD_END = "||";

    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public SealedLegacyForms(@Value("${bugzooky.forms.key}") String secret) {
        this.key = new SecretKeySpec(certain(() -> MessageDigest.getInstance("SHA-256")
                .digest(secret.getBytes(StandardCharsets.UTF_8))), "AES");
    }

    @Override
    public String sourcePage(String path) {
        return seal(path);
    }

    @Override
    public String fieldsPresent(List<String> fieldNames) {
        StringBuilder names = new StringBuilder();
        fieldNames.forEach(name -> names.append(name).append(FIELD_END));
        return seal(names.toString());
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<String> messages(HttpServletRequest request) {
        String key = request.getParameter(FLASH_KEY);
        HttpSession session = request.getSession(false);
        if (key == null || session == null || !(session.getAttribute(FLASH) instanceof Map)) {
            return List.of();
        }
        List<String> kept = ((Map<String, List<String>>) session.getAttribute(FLASH)).remove(key);
        return kept == null ? List.of() : kept;
    }

    @Override
    @SuppressWarnings("unchecked")
    public String keepForRedirect(HttpServletRequest request, String message) {
        HttpSession session = request.getSession();
        Map<String, List<String>> flash = (Map<String, List<String>>) session.getAttribute(FLASH);
        if (flash == null) {
            flash = new ConcurrentHashMap<>();
            session.setAttribute(FLASH, flash);
        }
        String key = Integer.toString(random.nextInt(Integer.MAX_VALUE));
        flash.put(key, new ArrayList<>(List.of(message)));
        return FLASH_KEY + "=" + key;
    }

    @Override
    public boolean sentFromAPage(HttpServletRequest request) {
        return open(request.getParameter(SOURCE_PAGE)).filter(page -> !page.isBlank()).isPresent();
    }

    /** As Stripes read them: a file field with no file name (none chosen) is left out. */
    @Override
    public Optional<Upload> upload(HttpServletRequest request, String fieldName) throws IOException {
        MultipartHttpServletRequest multipart = WebUtils.getNativeRequest(request, MultipartHttpServletRequest.class);
        MultipartFile file = multipart == null ? null : multipart.getFile(fieldName);
        if (file == null || file.getOriginalFilename() == null || file.getOriginalFilename().isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Upload(file.getOriginalFilename(), file.getContentType(), file.getBytes()));
    }

    /** What a sealed value says, or empty if it is missing or was not sealed with this app's key. */
    public Optional<String> open(String sealed) {
        if (sealed == null) {
            return Optional.empty();
        }
        try {
            byte[] bytes = Base64.getUrlDecoder().decode(sealed);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES));
            byte[] plain = cipher.doFinal(bytes, IV_BYTES, bytes.length - IV_BYTES);
            return Optional.of(new String(plain, StandardCharsets.UTF_8));
        } catch (IllegalArgumentException | GeneralSecurityException e) {
            return Optional.empty(); // not Base64, too short, forged, or sealed with another key
        }
    }

    String seal(String text) {
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        byte[] sealed = certain(() -> {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            return cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));
        });
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
                ByteBuffer.allocate(iv.length + sealed.length).put(iv).put(sealed).array());
    }

    /** A step with a key this class made and algorithms every Java runtime has, so it can't fail. */
    interface CertainStep<T> {
        T run() throws GeneralSecurityException;
    }

    static <T> T certain(CertainStep<T> step) {
        try {
            return step.run();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("A standard algorithm failed: " + e.getMessage(), e);
        }
    }
}
