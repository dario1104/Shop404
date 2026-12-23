<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="it">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#fafafa">
    <title>Esci | Shop404 Admin</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/admin.css">
</head>
<body class="admin-page login-page">
    <main class="login-layout">
        <p class="admin-label">Amministrazione catalogo</p>
        <section class="auth-card logout-card" aria-labelledby="logout-title">
            <p class="eyebrow">Sessione amministratore</p>
            <h1 id="logout-title">Vuoi uscire?</h1>
            <p class="muted-copy">La sessione verrà terminata su questo browser.</p>
            <form method="post" action="${pageContext.request.contextPath}/admin/logout" class="form-stack">
                <button class="button button-danger button-full" type="submit">Esci dall’area admin</button>
            </form>
            <a class="back-link" href="${pageContext.request.contextPath}/admin/products">Annulla e torna ai prodotti</a>
        </section>
    </main>
</body>
</html>
