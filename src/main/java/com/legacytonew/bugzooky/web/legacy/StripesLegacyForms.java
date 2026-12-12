package com.legacytonew.bugzooky.web.legacy;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;

import com.legacytonew.bugzooky.web.mvc.LegacyForms;
import net.sourceforge.stripes.action.FileBean;
import net.sourceforge.stripes.action.Message;
import net.sourceforge.stripes.action.SimpleMessage;
import net.sourceforge.stripes.controller.FlashScope;
import net.sourceforge.stripes.controller.StripesConstants;
import net.sourceforge.stripes.controller.StripesRequestWrapper;
import net.sourceforge.stripes.util.CryptoUtil;
import net.sourceforge.stripes.util.HtmlUtil;
import org.springframework.stereotype.Component;

/** {@link LegacyForms} read from, and written for, Stripes 1.6, as its form and messages tags do. */
@Component
public class StripesLegacyForms implements LegacyForms {

    @Override
    public String sourcePage(String path) {
        return CryptoUtil.encrypt(path);
    }

    @Override
    public String fieldsPresent(List<String> fieldNames) {
        return CryptoUtil.encrypt(HtmlUtil.combineValues(fieldNames));
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<String> messages(HttpServletRequest request) {
        Object messages = request.getAttribute(StripesConstants.REQ_ATTR_MESSAGES);
        if (!(messages instanceof List)) {
            return List.of();
        }
        Locale locale = request.getLocale();
        return ((List<Message>) messages).stream().map(m -> m.getMessage(locale)).collect(Collectors.toList());
    }

    @Override
    @SuppressWarnings("unchecked")
    public String keepForRedirect(HttpServletRequest request, String message) {
        // As ActionBeanContext.getMessages() kept them: a list in the request's flash scope.
        FlashScope flash = FlashScope.getCurrent(request, true);
        List<Message> messages = (List<Message>) flash.get(StripesConstants.REQ_ATTR_MESSAGES);
        if (messages == null) {
            messages = new ArrayList<>();
            flash.put(StripesConstants.REQ_ATTR_MESSAGES, messages);
        }
        messages.add(new SimpleMessage("{0}", message)); // the text as it is, not a pattern
        return StripesConstants.URL_KEY_FLASH_SCOPE_ID + "=" + flash.key();
    }

    /** As {@code ActionBeanContext.getSourcePage()} decides it, which the Stripes pages' check uses too. */
    @Override
    public boolean sentFromAPage(HttpServletRequest request) {
        String sourcePage = request.getParameter(StripesConstants.URL_KEY_SOURCE_PAGE);
        String decrypted = sourcePage == null ? null : CryptoUtil.decrypt(sourcePage);
        return decrypted != null && !decrypted.isBlank();
    }

    /**
     * Stripes leaves out a file field whose file name is empty (no file chosen). Its temporary file is
     * deleted once read; the legacy save left that to the container.
     */
    @Override
    public Optional<Upload> upload(HttpServletRequest request, String fieldName) throws IOException {
        StripesRequestWrapper wrapper = StripesRequestWrapper.findStripesWrapper(request);
        FileBean file = wrapper.isMultipart() ? wrapper.getFileParameterValue(fieldName) : null;
        if (file == null) {
            return Optional.empty();
        }
        try (InputStream in = file.getInputStream()) {
            return Optional.of(new Upload(file.getFileName(), file.getContentType(), in.readAllBytes()));
        } finally {
            file.delete();
        }
    }
}
