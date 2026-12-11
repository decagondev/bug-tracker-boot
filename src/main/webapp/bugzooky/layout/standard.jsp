<%@ include file="/bugzooky/taglibs.jsp" %>

<stripes:layout-definition>
    <!DOCTYPE html PUBLIC "-//W3C//DTD XHTML 1.0 Strict//EN" "http://www.w3.org/TR/xhtml1/DTD/xhtml1-strict.dtd">
    <html>
        <head>
            <title>Bugzooky - ${title}</title>
            <link rel="stylesheet" type="text/css" href="${ctx}/bugzooky/bugzooky.css"/>
            <script type="text/javascript" src="${ctx}/bugzooky/bugzooky.js"></script>
            <stripes:layout-component name="html-head"/>
        </head>
        <body>
            <div id="contentPanel">
                <stripes:layout-component name="header">
                    <jsp:include page="/bugzooky/layout/header.jsp"/>
                </stripes:layout-component>

                <div id="pageContent">
                    <div class="sectionTitle">${title}</div>
                    <stripes:messages/>
                    <stripes:layout-component name="contents"/>
                </div>

                <div id="footer">
                    <%-- W3.S12: the source viewer ("View this JSP", the source menu) is retired (DEV-003). --%>
                    Built on <a href="http://www.stripesframework.org">Stripes</a>
                </div>
            </div>
        </body>
    </html>
</stripes:layout-definition>
