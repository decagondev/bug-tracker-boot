package com.legacytonew.bugzooky.web.legacy.stripes;

import javax.servlet.http.HttpServletRequest;

import com.legacytonew.bugzooky.web.mvc.BadRequestPage;
import net.sourceforge.stripes.action.Resolution;
import net.sourceforge.stripes.controller.ExecutionContext;
import net.sourceforge.stripes.controller.Interceptor;
import net.sourceforge.stripes.controller.Intercepts;
import net.sourceforge.stripes.controller.LifecycleStage;
import net.sourceforge.stripes.controller.StripesConstants;

/**
 * Refuses a form post to a Stripes page that lacks Stripes' hidden {@code _sourcePage} field, with HTTP
 * 400 (DEV-010, RISK-005). Every legacy form is a {@code <stripes:form>}, which always sends it, so only
 * a crafted request lacks it. The legacy app saved such a post, showed Stripes' developer report when
 * it had errors (BHV-015), or failed with HTTP 500 on login.
 *
 * <p>Runs at handler resolution, after the login check ({@code SecurityInterceptor}, at bean
 * resolution), so an anonymous post to a protected page still goes to the login page first, and before
 * binding, so nothing is changed. Goes with Stripes (Wave 4).
 */
@Intercepts(LifecycleStage.HandlerResolution)
public class SourcePageRequiredInterceptor implements Interceptor {

    @Override
    public Resolution intercept(ExecutionContext context) throws Exception {
        HttpServletRequest request = context.getActionBeanContext().getRequest();
        // Missing, blank or not one Stripes encrypted: getSourcePage() decrypts, and is null for all three.
        if ("POST".equalsIgnoreCase(request.getMethod()) && context.getActionBeanContext().getSourcePage() == null) {
            return (req, response) -> BadRequestPage.write(response, BadRequestPage.NOT_FROM_A_PAGE);
        }
        return context.proceed();
    }
}
