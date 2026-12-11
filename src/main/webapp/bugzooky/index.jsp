<%-- This JSP demonstrates a common technique for making an ActionBean your default resource --%>
<%@ include file="taglibs.jsp"%>
<%-- W3.S11: the login page is Spring's; the bean is gone. --%>
<stripes:url var="url" value="/bugzooky/Login.action" prependContext="false" />
<jsp:forward page="${url}" />