var prodottiCorrenti = [];
var versioneRichiestaCatalogo = 0;
var catalogApiBaseUrl = $('meta[name="catalog-api-base-url"]').attr('content') || 'http://localhost:8080/api/catalog';
var apiBaseUrl = catalogApiBaseUrl.replace(/\/catalog\/?$/, '');
var catalogImageBaseUrl = $('meta[name="catalog-image-base-url"]').attr('content')
  || window.location.origin + '/images';
var cartApiBaseUrl = apiBaseUrl + '/cart';
var timerNotificaCarrello;

// UUID fixo per single-user system:.functions across diversi origins (localhost/127.0.0.1)
var DEFAULT_CART_ID = '00000000-0000-4000-8000-000000000001';

function getCartId() {
  return DEFAULT_CART_ID;
}

function setCartId(id) {
  // No-op: con UUID fixo non serve aggiornare localStorage
}
function immagineUrl(value) {
  if (!value) return value;
  var imageName = value.match(/^\/?(?:api\/catalog\/)?images\/([^/?#]+)$/)
    || value.match(/^\/shop404-product-catalog\/images\/([^/?#]+)$/)
    || value.match(/^\/?immagini\/([^/?#]+)$/);
  if (!imageName) return value;
  return catalogImageBaseUrl.replace(/\/$/, '') + '/' + encodeURIComponent(imageName[1]);
}

$(document).ready(function () {
  if ($('#sidebar-categorie').length === 0) {
    return;
  }

  aggiornaContatoreCarrello();
  caricaTutteLeCategorie();

  $('#sidebar-categorie nav').on('click', '.categoria-link', function () {
    var categoria = $(this).val();
    var nomeCategoria = $(this).text().trim();
    $('.categoria-link').removeClass('attiva').attr('aria-current', null);
    $(this).addClass('attiva').attr('aria-current', 'true');
    $('#categoria-selezionata').text(nomeCategoria);
    $('#apri-categorie').attr('aria-label', 'Categoria selezionata: ' + nomeCategoria + '. Apri categorie');
    if (categoria === '') {
      caricaTutteLeCategorie();
    } else {
      caricaProdotti(categoria);
    }
    chiudiSidebarCategorie();
  });

  $('#apri-categorie').on('click', apriSidebarCategorie);
  $('#chiudi-categorie').on('click', chiudiSidebarCategorie);
  $('#sfondo-categorie').on('click', chiudiSidebarCategorie);

  $('#ricerca').on('input', function () {
    mostraProdotti(prodottiCorrenti);
  });

  $('#ordinamento').on('change', function () {
    mostraProdotti(prodottiCorrenti);
  });

  $('#azzera-filtri').on('click', function () {
    $('#ordinamento').val('predefinito');
    mostraProdotti(prodottiCorrenti);
  });

  $('#chiudi-modale').on('click', chiudiModale);
  $('.modale-sfondo').on('click', chiudiModale);

  $(document).on('keydown', function (evento) {
    if (evento.key === 'Tab' && $('#sidebar-categorie').hasClass('aperta')) {
      var elementiFocus = $('#sidebar-categorie').find('button, a[href], [tabindex]:not([tabindex="-1"])');
      var primo = elementiFocus.get(0);
      var ultimo = elementiFocus.get(elementiFocus.length - 1);

      if (evento.shiftKey && document.activeElement === primo) {
        evento.preventDefault();
        $(ultimo).focus();
      } else if (!evento.shiftKey && document.activeElement === ultimo) {
        evento.preventDefault();
        $(primo).focus();
      }
    }

    if (evento.key === 'Escape') {
      chiudiModale();
      chiudiSidebarCategorie();
    }
  });
});

function apriSidebarCategorie() {
  $('#sidebar-categorie').addClass('aperta').attr('aria-hidden', 'false').prop('inert', false);
  $('#sfondo-categorie').addClass('visibile').attr('aria-hidden', 'false');
  $('#apri-categorie').attr('aria-expanded', 'true');
  $('body').addClass('categorie-aperta');
  $('#chiudi-categorie').focus();
}

function chiudiSidebarCategorie() {
  var eraAperta = $('#sidebar-categorie').hasClass('aperta');
  $('#sidebar-categorie').removeClass('aperta').attr('aria-hidden', 'true').prop('inert', true);
  $('#sfondo-categorie').removeClass('visibile').attr('aria-hidden', 'true');
  $('#apri-categorie').attr('aria-expanded', 'false');
  $('body').removeClass('categorie-aperta');
  if (eraAperta) {
    $('#apri-categorie').focus();
  }
}

function caricaProdotti(categoria) {
  var versioneRichiesta = ++versioneRichiestaCatalogo;
  var url = catalogApiBaseUrl + '/products/random?category=' + encodeURIComponent(categoria);

  $('#elenco-prodotti').empty();
  $('#stato').text('Caricamento prodotti...').show();

  $.get(url, function (xml) {
    if (versioneRichiesta !== versioneRichiestaCatalogo) {
      return;
    }

    prodottiCorrenti = estraiProdotti(xml);
    mostraProdotti(prodottiCorrenti);
  }, 'xml').fail(function () {
    if (versioneRichiesta === versioneRichiestaCatalogo) {
      mostraErroreCatalogo();
    }
  });
}

function caricaTutteLeCategorie() {
  var versioneRichiesta = ++versioneRichiestaCatalogo;

  $('#elenco-prodotti').empty();
  $('#stato').text('Caricamento catalogo...').show();

  $.get(catalogApiBaseUrl + '/categories', function (xml) {
    if (versioneRichiesta !== versioneRichiestaCatalogo) {
      return;
    }

    var categorie = [];
    $(xml).find('categorie > categoria').each(function () {
      var nome = $(this).find('nome').first().text().trim();
      if (nome) {
        categorie.push(nome);
      }
    });

    mostraCategorie(categorie);
    if (categorie.length === 0) {
      prodottiCorrenti = [];
      mostraProdotti(prodottiCorrenti);
      return;
    }

    var prodottiPerCategoria = new Array(categorie.length);
    var richiestePendenti = categorie.length;
    var erroreRichiesta = false;

    function completaRichiesta() {
      richiestePendenti -= 1;
      if (richiestePendenti !== 0 || versioneRichiesta !== versioneRichiestaCatalogo) {
        return;
      }
      if (erroreRichiesta) {
        mostraErroreCatalogo();
        return;
      }
      prodottiCorrenti = [].concat.apply([], prodottiPerCategoria);
      mostraProdotti(prodottiCorrenti);
    }

    $.each(categorie, function (indice, categoria) {
      $.get(catalogApiBaseUrl + '/products/random?category=' + encodeURIComponent(categoria), function (productsXml) {
        if (versioneRichiesta === versioneRichiestaCatalogo) {
          prodottiPerCategoria[indice] = estraiProdotti(productsXml);
        }
        completaRichiesta();
      }, 'xml').fail(function () {
        erroreRichiesta = true;
        completaRichiesta();
      });
    });
  }, 'xml').fail(function () {
    if (versioneRichiesta === versioneRichiestaCatalogo) {
      mostraErroreCatalogo();
    }
  });
}

function mostraCategorie(categorie) {
  var navigazione = $('#sidebar-categorie nav[aria-label="Categorie prodotti"]');
  navigazione.find('.categoria-link[data-dinamica="true"]').remove();

  $.each(categorie, function (indice, categoria) {
    var etichetta = categoria.charAt(0).toLocaleUpperCase('it-IT') + categoria.slice(1);
    $('<button>')
      .attr('type', 'button')
      .addClass('categoria-link')
      .attr('data-dinamica', 'true')
      .val(categoria)
      .text(etichetta)
      .appendTo(navigazione);
  });
}

function mostraErroreCatalogo() {
  prodottiCorrenti = [];
  $('#elenco-prodotti').empty();
  $('#stato').text('Catalogo temporaneamente non disponibile. Riprova tra poco.').show();
}

function estraiProdotti(xml) {
  var prodotti = [];

  $(xml).find('prodotto').each(function () {
    var elemento = $(this);

    prodotti.push({
      id: elemento.find('id').text(),
      nome: elemento.find('nome').text(),
      marca: elemento.find('marca').text(),
      prezzo: parseFloat(elemento.find('prezzo').text()),
      immagine: elemento.find('immagine').text(),
      descrizione: elemento.find('descrizione').text(),
      descrizioneEstesa: elemento.find('descrizioneEstesa').text(),
      disponibilita: elemento.find('disponibilita').text()
    });
  });

  return prodotti;
}

function mostraProdotti(prodotti) {
  var risultati = filtraProdotti(prodotti);
  var contenitore = $('#elenco-prodotti');
  var stato = $('#stato').show();

  risultati = ordinaProdotti(risultati);
  contenitore.empty();

  if (prodotti.length === 0) {
    stato.text('Nessun prodotto disponibile');
    return;
  }

  if (risultati.length === 0) {
    stato.text('Nessun prodotto trovato con i criteri scelti.');
    return;
  }

  $.each(risultati, function (indice, prodotto) {
    contenitore.append(creaCard(prodotto));
  });

  stato.empty().hide();
}

function filtraProdotti(prodotti) {
  var parole = $('#ricerca').val().toLowerCase().trim().split(/\s+/);

  if (parole[0] === '') {
    return prodotti;
  }

  return $.grep(prodotti, function (prodotto) {
    var contenuto = (prodotto.nome + ' ' + prodotto.marca + ' ' + prodotto.descrizione + ' ' + prodotto.descrizioneEstesa).toLowerCase();
    var corrisponde = true;

    $.each(parole, function (indice, parola) {
      if (contenuto.indexOf(parola) === -1) {
        corrisponde = false;
        return false;
      }
    });

    return corrisponde;
  });
}

function ordinaProdotti(prodotti) {
  var criterio = $('#ordinamento').val();
  var copia = prodotti.slice();

  if (criterio === 'nome-asc') {
    copia.sort(function (a, b) {
      return a.nome.localeCompare(b.nome);
    });
  } else if (criterio === 'nome-desc') {
    copia.sort(function (a, b) {
      return b.nome.localeCompare(a.nome);
    });
  } else if (criterio === 'prezzo-asc') {
    copia.sort(function (a, b) {
      return a.prezzo - b.prezzo;
    });
  } else if (criterio === 'prezzo-desc') {
    copia.sort(function (a, b) {
      return b.prezzo - a.prezzo;
    });
  }

  return copia;
}

function creaCard(prodotto) {
  var card = $('<article>').addClass('card');
  var azioni = $('<div>').addClass('card-azioni');

  if (prodotto.immagine) {
    $('<img>')
      .attr('src', immagineUrl(prodotto.immagine))
      .attr('alt', prodotto.nome)
      .addClass('card-immagine')
      .on('click', function () {
        apriModale(prodotto);
      })
      .appendTo(card);
  }

  var corpo = $('<div>').addClass('card-corpo').appendTo(card);

  $('<p>').addClass('card-marca').text(prodotto.marca).appendTo(corpo);
  $('<h2>').addClass('card-nome').append(
    $('<button>')
      .attr('type', 'button')
      .text(prodotto.nome)
    .on('click', function () {
      apriModale(prodotto);
    })
  ).appendTo(corpo);
  $('<p>').addClass('card-descrizione').text(prodotto.descrizione).appendTo(corpo);
  $('<p>').addClass('card-prezzo').text(formattaPrezzo(prodotto.prezzo)).appendTo(corpo);
  $('<p>').addClass('card-disponibilita').text(prodotto.disponibilita).appendTo(corpo);

  $('<button>')
    .attr('type', 'button')
    .addClass('pulsante pulsante-secondario')
    .text('Visualizza dettagli')
    .on('click', function () {
      apriModale(prodotto);
    })
    .appendTo(azioni);

  $('<button>')
    .attr('type', 'button')
    .addClass('pulsante')
    .addClass('pulsante-aggiungi-carrello')
    .text('Aggiungi al carrello')
    .on('click', function () {
      aggiungiAlCarrello(prodotto, $(this));
    })
    .appendTo(azioni);

  azioni.appendTo(corpo);

  return card;
}

function formattaPrezzo(prezzo) {
  return prezzo.toFixed(2).replace('.', ',') + ' €';
}

function apriModale(prodotto) {
  var contenuto = $('#contenuto-modale');

  contenuto.empty();

  if (prodotto.immagine) {
    $('<img>')
      .attr('src', immagineUrl(prodotto.immagine))
      .attr('alt', prodotto.nome)
      .addClass('modale-immagine')
      .appendTo(contenuto);
  }

  $('<h2>').attr('id', 'modale-titolo').text(prodotto.nome).appendTo(contenuto);
  $('<p>').addClass('modale-marca').text(prodotto.marca).appendTo(contenuto);
  $('<p>').addClass('modale-prezzo').text(formattaPrezzo(prodotto.prezzo)).appendTo(contenuto);
  $('<p>').addClass('modale-descrizione').text(prodotto.descrizioneEstesa || prodotto.descrizione).appendTo(contenuto);
  $('<p>').addClass('modale-disponibilita').text('Disponibilità: ' + prodotto.disponibilita).appendTo(contenuto);

  $('<button>')
    .attr('type', 'button')
    .addClass('pulsante')
    .addClass('pulsante-aggiungi-carrello')
    .text('Aggiungi al carrello')
    .on('click', function () {
      aggiungiAlCarrello(prodotto, $(this));
      chiudiModale();
    })
    .appendTo(contenuto);

  $('#modale-prodotto').addClass('aperta');
  $('body').addClass('modale-aperta');
}

function chiudiModale() {
  $('#modale-prodotto').removeClass('aperta');
  $('body').removeClass('modale-aperta');
  $('#contenuto-modale').empty();
}

function aggiungiAlCarrello(prodotto, pulsante) {
  if (prodotto.disponibilita !== 'Disponibile') {
    window.alert('Prodotto non disponibile: non è stato aggiunto al carrello.');
    return;
  }
  if (pulsante) pulsante.prop('disabled', true);
  $.ajax({
    url: cartApiBaseUrl + '/items',
    method: 'POST',
    contentType: 'application/json',
    dataType: 'xml',
    headers: { 'X-Cart-Id': getCartId() },
    data: JSON.stringify({ productId: Number(prodotto.id), quantity: 1 })
  }).done(function (data, textStatus, xhr) {
    var newCartId = xhr.getResponseHeader('X-Cart-Id');
    if (newCartId) setCartId(newCartId);
    aggiornaContatoreCarrello();
    window.alert('Aggiunto al carrello: ' + prodotto.nome + '.');
  }).fail(function (xhr) {
    var messaggio = $(xhr.responseXML).find('messaggio').first().text();
    var prodottoNonDisponibile = (xhr.status === 400 || xhr.status === 404)
      && /non disponibile|esaurit|non trovato|quantità insufficiente/i.test(messaggio);
    if (prodottoNonDisponibile) {
      prodotto.disponibilita = 'Esaurito';
      var card = pulsante ? pulsante.closest('.card-corpo') : $();
      card.find('.card-disponibilita').text('Esaurito');
      card.find('.pulsante-aggiungi-carrello').prop('disabled', true);
      $('#contenuto-modale .modale-disponibilita').text('Disponibilità: Esaurito');
      $('#contenuto-modale .pulsante-aggiungi-carrello').prop('disabled', true);
      messaggio = 'Prodotto non più disponibile: non è stato aggiunto al carrello.';
    }
    window.alert(messaggio || 'Impossibile aggiungere il prodotto al carrello. Riprova tra poco.');
  }).always(function () {
    if (pulsante && prodotto.disponibilita === 'Disponibile') pulsante.prop('disabled', false);
  });
}

function mostraNotificaCarrello(messaggio, errore) {
  var notifica = $('#notifica-carrello');
  if (!notifica.length) return;

  window.clearTimeout(timerNotificaCarrello);
  notifica.toggleClass('notifica-errore', Boolean(errore))
    .text(messaggio)
    .prop('hidden', false);

  timerNotificaCarrello = window.setTimeout(function () {
    notifica.empty().prop('hidden', true).removeClass('notifica-errore');
  }, 4500);
}

function aggiornaContatoreCarrello() {
  $.ajax({ url: cartApiBaseUrl, dataType: 'xml', headers: { 'X-Cart-Id': getCartId() } }).done(function (xml) {
    var totaleArticoli = 0;

    $(xml).find('carrello > elemento').each(function () {
      totaleArticoli += parseInt($(this).find('quantita').text(), 10) || 0;
    });

    $('#contatore-carrello').text(totaleArticoli);
  });
}
