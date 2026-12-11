package com.legacytonew.bugzooky.web.legacy;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;

import com.legacytonew.bugzooky.web.mvc.LegacyForms;
import net.sourceforge.stripes.action.ActionBean;
import net.sourceforge.stripes.action.Message;
import net.sourceforge.stripes.controller.StripesConstants;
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
        List<String> all = new ArrayList<>();
        if (errors != null) {
            Locale locale = request.getLocale();
            // As <stripes:errors/>: the form's own (global) errors first, then each field's.
            errors.getOrDefault(ValidationErrors.GLOBAL_ERROR, List.of()).forEach(e -> all.add(e.getMessage(locale)));
            errors.forEach((field, list) -> {
                if (!ValidationErrors.GLOBAL_ERROR.equals(field)) {
                    list.forEach(e -> all.add(e.getMessage(locale)));
                }
            });
        }
        return all;
    }

    @Override
    public boolean hasErrors(HttpServletRequest request, String fieldName) {
        ValidationErrors errors = validationErrors(request);
        return errors != null && errors.get(fieldName) != null;
    }

    private static ValidationErrors validationErrors(HttpServletRequest request) {
        Object bean = request.getAttribute(StripesConstants.REQ_ATTR_ACTION_BEAN);
        return bean instanceof ActionBean ? ((ActionBean) bean).getContext().getValidationErrors() : null;
    }
}
