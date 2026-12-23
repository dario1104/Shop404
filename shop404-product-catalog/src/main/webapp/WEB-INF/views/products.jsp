<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="it">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#fafafa">
    <title>Gestione prodotti | Shop404 Admin</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/admin.css?v=20261223-2">
</head>
<body class="admin-page">
    <div class="admin-shell">
        <header class="admin-topbar">
            <p class="admin-label">Amministrazione catalogo</p>
            <nav class="topbar-actions" aria-label="Navigazione amministratore">
                <form method="post" action="${pageContext.request.contextPath}/admin/logout">
                    <button class="button button-outline" type="submit">Logout</button>
                </form>
            </nav>
        </header>

        <main>
            <c:if test="${not empty error}">
                <div class="alert alert-error" role="alert">
                    <c:out value="${error}"/>
                </div>
            </c:if>

            <section class="page-heading">
                <div>
                    <p class="eyebrow">Catalogo</p>
                    <h1>Prodotti</h1>
                    <p class="muted-copy">Gestisci le schede, lo stock e la pubblicazione nel negozio.</p>
                </div>
                <a class="button button-primary" href="${pageContext.request.contextPath}/admin/products?action=new">
                    <span aria-hidden="true">+</span> Nuovo prodotto
                </a>
            </section>

            <section class="table-card" aria-label="Elenco prodotti">
                <c:choose>
                    <c:when test="${empty products}">
                        <div class="empty-state">
                            <h2>Il catalogo è vuoto</h2>
                            <p class="muted-copy">Crea la prima scheda per iniziare a pubblicare prodotti.</p>
                            <a class="button button-primary" href="${pageContext.request.contextPath}/admin/products?action=new">Crea prodotto</a>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="table-toolbar">
                            <h2>Tutti i prodotti</h2>
                        </div>
                        <div class="table-scroll">
                            <table class="product-table">
                                <thead>
                                    <tr>
                                        <th scope="col">Prodotto</th>
                                        <th scope="col">Categoria</th>
                                        <th scope="col">Prezzo</th>
                                        <th scope="col">Stock</th>
                                        <th scope="col">Stato</th>
                                        <th scope="col" class="actions-heading">Azioni</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <c:forEach var="p" items="${products}">
                                        <tr>
                                            <td class="product-name"><c:out value="${p.name}"/></td>
                                            <td><span class="category-label"><c:out value="${p.category}"/></span></td>
                                            <td class="price-cell">€ <c:out value="${p.price}"/></td>
                                            <td>
                                                <span class="stock-badge ${p.stockQuantity gt 0 ? 'stock-available' : 'stock-empty'}">
                                                    <c:out value="${p.stockQuantity}"/>
                                                    <c:choose>
                                                        <c:when test="${p.stockQuantity gt 0}"> disponibili</c:when>
                                                        <c:otherwise> esaurito</c:otherwise>
                                                    </c:choose>
                                                </span>
                                            </td>
                                            <td>
                                                <span class="status-badge ${p.active ? 'status-active' : 'status-inactive'}">
                                                    <c:out value="${p.active ? 'Attivo' : 'Disattivato'}"/>
                                                </span>
                                            </td>
                                            <td>
                                                <div class="row-actions">
                                                    <a class="button button-small button-outline"
                                                       href="${pageContext.request.contextPath}/admin/products?action=edit&amp;id=${p.id}"
                                                       aria-label="Modifica prodotto ${p.id}">Modifica</a>
                                                    <c:choose>
                                                        <c:when test="${p.active}">
                                                            <form method="post" action="${pageContext.request.contextPath}/admin/products">
                                                                <input type="hidden" name="action" value="deactivate">
                                                                <input type="hidden" name="id" value="${p.id}">
                                                                <button class="button button-small button-danger-quiet" type="submit"
                                                                        aria-label="Disattiva prodotto ${p.id}">Disattiva</button>
                                                            </form>
                                                        </c:when>
                                                        <c:otherwise>
                                                            <form method="post" action="${pageContext.request.contextPath}/admin/products">
                                                                <input type="hidden" name="action" value="activate">
                                                                <input type="hidden" name="id" value="${p.id}">
                                                                <button class="button button-small button-success-quiet" type="submit"
                                                                        aria-label="Riattiva prodotto ${p.id}">Riattiva</button>
                                                            </form>
                                                        </c:otherwise>
                                                    </c:choose>
                                                </div>
                                            </td>
                                        </tr>
                                    </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:otherwise>
                </c:choose>
            </section>
        </main>

        <footer class="admin-footer">Shop404 · Console amministratore</footer>
    </div>
</body>
</html>
