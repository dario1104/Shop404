
<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="it">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#fafafa">
    <title>Accesso amministratore | Shop404</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/admin.css">
</head>
<body class="admin-page login-page">
    <main class="login-layout">
        <p class="admin-label">Amministrazione catalogo</p>

        <section class="auth-card" aria-labelledby="login-title">
            <p class="eyebrow">Area riservata</p>
            <h1 id="login-title">Bentornato</h1>
            <p class="muted-copy">Accedi per gestire prodotti del catalogo</p>

            <c:if test="${not empty error}">
                <div class="alert alert-error" role="alert">
                    <c:out value="${error}"/>
                </div>
            </c:if>

            <form method="post" action="${pageContext.request.contextPath}/admin/login" class="form-stack">
                <div class="field">
                    <label for="username">Nome utente</label>
                    <input id="username" name="username" type="text" required autocomplete="username"
                           autocapitalize="none" spellcheck="false" autofocus>
                </div>
                <div class="field">
                    <label for="password">Password</label>
                    <input id="password" name="password" type="password" required autocomplete="current-password">
                </div>
                <button class="button button-primary button-full" type="submit">Accedi all’area admin</button>
            </form>

        </section>
        <p class="login-footnote">Accesso riservato all’amministratore del catalogo.</p>
    </main>
</body>
</html>
