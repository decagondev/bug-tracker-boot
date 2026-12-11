package com.legacytonew.bugzooky.web.legacy;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;

import com.legacytonew.bugzooky.web.mvc.LegacyForms;
import net.sourceforge.stripes.action.ActionBean;
import net.sourceforge.stripes.action.FileBean;
import net.sourceforge.stripes.action.Message;
import net.sourceforge.stripes.controller.StripesConstants;
import net.sourceforge.stripes.controller.StripesRequestWrapper;
import net.sourceforge.stripes.util.CryptoUtil;
import net.sourceforge.stripes.util.HtmlUtil;
import net.sourceforge.stripes.validation.ValidationError;
import net.sourceforge.stripes.validation.ValidationErrors;
import org.springframework.stereotype.Component;

/** {@link LegacyForms} read from, and written for, Stripes 1.6, as its form, errors and messages tags do. */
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
    public List<String> errors(HttpServletRequest request) {
        ValidationErrors errors = validationErrors(request);
        if (errors == null) {
            return List.of();
        }
        SortedSet<ValidationError> sorted = new TreeSet<>(StripesLegacyForms::compareAsErrorsTag);
        errors.values().forEach(sorted::addAll);
        Locale locale = request.getLocale();
        return sorted.stream().map(e -> e.getMessage(locale)).collect(Collectors.toList());
    }

    /**
     * The order {@code <stripes:errors/>} lists errors in (Stripes 1.6's {@code ErrorsTag.ErrorComparator},
     * which a sorted set uses): form-wide errors first, then by field name, a field's own in the order
     * added; an error equal to one already listed is dropped.
     */
    static int compareAsErrorsTag(ValidationError a, ValidationError b) {
        if (a.equals(b)) {
            return 0;
        }
        boolean aGlobal = isGlobal(a.getFieldName());
        boolean bGlobal = isGlobal(b.getFieldName());
        if (aGlobal != bGlobal) {
            return aGlobal ? -1 : 1;
        }
        if (a.getFieldName() == null || b.getFieldName() == null) {
            return a.getFieldName() == b.getFieldName() ? 0 : 1; // Stripes threw here; keep both
        }
        int byName = a.getFieldName().compareTo(b.getFieldName());
        return byName == 0 ? 1 : byName;
    }

    private static boolean isGlobal(String fieldName) {
        return fieldName == null || ValidationErrors.GLOBAL_ERROR.equals(fieldName);
    }

    @Override
    public boolean hasErrors(HttpServletRequest request, String fieldName) {
        ValidationErrors errors = validationErrors(request);
        return errors != null && errors.get(fieldName) != null;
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

    private static ValidationErrors validationErrors(HttpServletRequest request) {
        Object bean = request.getAttribute(StripesConstants.REQ_ATTR_ACTION_BEAN);
        return bean instanceof ActionBean ? ((ActionBean) bean).getContext().getValidationErrors() : null;
    }
}
