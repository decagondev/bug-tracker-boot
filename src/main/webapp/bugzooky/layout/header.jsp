<%@ include file="/bugzooky/taglibs.jsp" %>

<div id="imageHeader">
    <table style="padding: 5px; margin: 0px; width: 100%;">
        <tr>
            <td id="pageHeader">bugzooky: stripes demo application</td>
            <td id="loginInfo">
                <c:if test="${not empty user}">
                    <%-- DEV-018 (BUG-031): the name is printed as text, not markup. --%>
                    <c:set var="welcomeName"><stripes:format value="${user}" formatType="full" formatPattern="%F %L" /></c:set>
                    Welcome: <c:out value="${welcomeName}"/>
                    |
                    <stripes:link beanclass="net.sourceforge.stripes.examples.bugzooky.LogoutActionBean">Logout</stripes:link>
                </c:if>
            </td>
        </tr>
    </table>
    <div id="navLinks">
        <%-- DEV-017 (BUG-005): the "<< Back To Examples Index" link pointed at a page that was never ported. --%>
        <stripes:link beanclass="net.sourceforge.stripes.examples.bugzooky.BugListActionBean">Bug List</stripes:link>
        <stripes:link beanclass="net.sourceforge.stripes.examples.bugzooky.SingleBugActionBean">Add Bug</stripes:link>
        <stripes:link beanclass="net.sourceforge.stripes.examples.bugzooky.MultiBugActionBean">Bulk Add</stripes:link>
        <stripes:link beanclass="net.sourceforge.stripes.examples.bugzooky.AdministerComponentsActionBean">Administer</stripes:link>
    </div>
</div>