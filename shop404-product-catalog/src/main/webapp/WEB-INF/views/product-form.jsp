<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="editing" value="${product.id gt 0}"/>
<!DOCTYPE html>
<html lang="it">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#fafafa">
    <title><c:choose><c:when test="${editing}">Modifica prodotto</c:when><c:otherwise>Nuovo prodotto</c:otherwise></c:choose> | Shop404 Admin</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/admin.css">
</head>
<body class="admin-page">
    <div class="admin-shell admin-shell-narrow">
        <header class="admin-topbar">
            <p class="admin-label">Amministrazione catalogo</p>
            <a class="button button-quiet" href="${pageContext.request.contextPath}/admin/products">← Elenco prodotti</a>
        </header>

        <main>
            <c:if test="${not empty error}">
                <div class="alert alert-error" role="alert">
                    <c:out value="${error}"/>
                </div>
            </c:if>

            <section class="page-heading form-heading">
                <div>
                    <p class="eyebrow">Catalogo</p>
                    <h1><c:choose><c:when test="${editing}">Modifica prodotto</c:when><c:otherwise>Nuovo prodotto</c:otherwise></c:choose></h1>
                    <p class="muted-copy">Inserisci le informazioni che verranno mostrate nel negozio.</p>
                </div>
            </section>

            <form method="post" enctype="multipart/form-data"
                  action="${pageContext.request.contextPath}/admin/products" class="form-card">
                <input type="hidden" name="action" value="${editing ? 'update' : 'create'}">
                <c:if test="${editing}">
                    <input type="hidden" name="id" value="${product.id}">
                </c:if>

                <section class="form-section" aria-labelledby="details-title">
                    <div class="form-section-heading">
                        <h2 id="details-title">Dettagli prodotto</h2>
                        <p>Nome e descrizioni della scheda.</p>
                    </div>
                    <div class="field">
                        <label for="name">Nome prodotto <span class="required-mark">*</span></label>
                        <input id="name" name="name" type="text" maxlength="200" required
                               value="<c:out value='${product.name}'/>" placeholder="Es. Lampada da tavolo">
                    </div>
                    <div class="field">
                        <label for="description">Descrizione breve</label>
                        <textarea id="description" name="description" rows="3"
                                  placeholder="Una breve descrizione per la scheda"><c:out value="${product.description}"/></textarea>
                    </div>
                    <div class="field">
                        <label for="extendedDescription">Descrizione estesa</label>
                        <textarea id="extendedDescription" name="extendedDescription" rows="5"
                                  placeholder="Dettagli aggiuntivi sul prodotto"><c:out value="${product.extendedDescription}"/></textarea>
                    </div>
                </section>

                <section class="form-section" aria-labelledby="classification-title">
                    <div class="form-section-heading">
                        <h2 id="classification-title">Classificazione e prezzo</h2>
                        <p>Organizza il prodotto e indica il prezzo di vendita.</p>
                    </div>
                    <div class="field-grid">
                        <div class="field">
                            <label for="category">Categoria <span class="required-mark">*</span></label>
                            <select id="category" name="category" required>
                                <option value="">Seleziona una categoria</option>
                                <option value="elettronica" ${product.category eq 'elettronica' ? 'selected' : ''}>Elettronica</option>
                                <option value="libri" ${product.category eq 'libri' ? 'selected' : ''}>Libri</option>
                                <option value="abbigliamento" ${product.category eq 'abbigliamento' ? 'selected' : ''}>Abbigliamento</option>
                                <option value="casa" ${product.category eq 'casa' ? 'selected' : ''}>Casa</option>
                                <option value="sport" ${product.category eq 'sport' ? 'selected' : ''}>Sport</option>
                            </select>
                        </div>
                        <div class="field">
                            <label for="brand">Marca</label>
                            <input id="brand" name="brand" type="text" value="<c:out value='${product.brand}'/>"
                                   placeholder="Es. Shop404">
                        </div>
                        <div class="field">
                            <label for="price">Prezzo (€) <span class="required-mark">*</span></label>
                            <input id="price" name="price" type="number" min="0" step="0.01" required
                                   value="<c:out value='${product.price}'/>" placeholder="0,00">
                        </div>
                        <div class="field">
                            <label for="stockQuantity">Quantità disponibile <span class="required-mark">*</span></label>
                            <input id="stockQuantity" name="stockQuantity" type="number" min="0" step="1" required
                                   value="<c:out value='${product.stockQuantity}'/>">
                            <span class="field-help">Con quantità 0 il prodotto risulta esaurito e non appare nel catalogo pubblico.</span>
                        </div>
                    </div>
                </section>

                <section class="form-section" aria-labelledby="image-title">
                    <div class="form-section-heading">
                        <h2 id="image-title">Immagine</h2>
                        <p>Facoltativa. Formati PNG, JPEG o GIF, massimo 5 MB.</p>
                    </div>
                    <input type="hidden" name="existingImage" value="<c:out value='${product.image}'/>">
                    <div class="field">
                        <label for="imageFile">Carica immagine</label>
                        <input id="imageFile" class="file-input" type="file" name="imageFile"
                               accept="image/png,image/jpeg,image/gif">
                    </div>
                    <c:if test="${not empty product.image}">
                        <p class="current-image">Immagine attuale: <code><c:out value="${product.image}"/></code></p>
                    </c:if>
                </section>

                <section class="visibility-card">
                    <div>
                        <strong>Pubblicazione</strong>
                        <p>Un prodotto disattivato non è visibile nel catalogo, ma resta salvato e può essere riattivato.</p>
                    </div>
                    <label class="switch-row" for="active">
                        <input type="hidden" name="active" value="false">
                        <input id="active" type="checkbox" name="active" value="true" ${product.active ? 'checked' : ''}>
                        <span>Prodotto attivo</span>
                    </label>
                </section>

                <div class="form-actions">
                    <a class="button button-quiet" href="${pageContext.request.contextPath}/admin/products">Annulla</a>
                    <button class="button button-primary" type="submit">
                        <c:choose><c:when test="${editing}">Salva modifiche</c:when><c:otherwise>Crea prodotto</c:otherwise></c:choose>
                    </button>
                </div>
            </form>
        </main>
        <footer class="admin-footer">Shop404 · Console amministratore</footer>
    </div>
</body>
</html>
