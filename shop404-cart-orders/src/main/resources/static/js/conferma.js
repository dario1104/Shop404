$(function () {
  var apiBaseUrl = ($('meta[name="catalog-api-base-url"]').attr('content') || 'http://localhost:8080/api/catalog').replace(/\/catalog\/?$/, '');
  var id = new URLSearchParams(window.location.search).get('id');
  var dati = sessionStorage.getItem('shop404-last-order');
  sessionStorage.removeItem('shop404-last-order');

  if (dati) {
    try {
      var doc = new DOMParser().parseFromString(dati, 'application/xml');
      var radice = doc.documentElement;
      if (radice && radice.nodeName === 'ordine' && !doc.getElementsByTagName('parsererror').length
          && (!id || id === radice.getAttribute('id'))) {
        id = radice.getAttribute('id');
        mostraOrdine(radice);
        return;
      }
    } catch (e) {
      // Si passa al caricamento dal backend.
    }
  }

  if (!id) {
    mostraErroreConferma('Ordine non disponibile.');
    return;
  }

  $.get(apiBaseUrl + '/orders/' + encodeURIComponent(id), function (xml) {
    var ordine = $(xml).find('ordine').first();
    if (!ordine.length) {
      mostraErroreConferma('Ordine non disponibile.');
      return;
    }
    mostraOrdine(ordine[0]);
  }, 'xml').fail(function (xhr) {
    var messaggio = $(xhr.responseXML).find('messaggio').first().text();
    mostraErroreConferma(messaggio || 'Ordine non disponibile.');
  });
});

function mostraOrdine(ordine) {
  var contenitore = $('#conferma-ordine').empty().removeClass('conferma-errore');
  var totale = Number($(ordine).find('totale').first().text());
  $('<p>').addClass('conferma-esito').text('Grazie per il tuo acquisto!').appendTo(contenitore);
  $('<p>').addClass('conferma-numero')
    .text('Il tuo ordine è stato registrato correttamente.')
    .appendTo(contenitore);

  var riepilogo = $('<div>').addClass('conferma-totale').appendTo(contenitore);
  $('<span>').text('Totale ordine').appendTo(riepilogo);
  $('<strong>').text(formattaPrezzoConferma(totale)).appendTo(riepilogo);

  var elementi = $(ordine).find('elementi > elemento');
  if (elementi.length) {
    var prodotti = $('<section>').addClass('conferma-prodotti').appendTo(contenitore);
    $('<h2>').text('Prodotti acquistati').appendTo(prodotti);
    var elenco = $('<ul>').addClass('conferma-elementi').appendTo(prodotti);
    elementi.each(function () {
      var elemento = $(this);
      var nome = elemento.find('nome').first().text().trim();
      var quantita = elemento.find('quantita').first().text().trim();
      var subtotale = Number(elemento.find('subtotale').text());
      var riga = $('<li>').addClass('conferma-elemento').appendTo(elenco);
      var descrizione = $('<div>').addClass('conferma-prodotto-info').appendTo(riga);
      $('<strong>').text(nome || 'Prodotto').appendTo(descrizione);
      $('<span>').text('Quantità: ' + (quantita || '—')).appendTo(descrizione);
      $('<strong>').addClass('conferma-subtotale')
        .text(formattaPrezzoConferma(subtotale))
        .appendTo(riga);
    });
  } else {
    $('<p>').addClass('conferma-senza-prodotti')
      .text('I dettagli dei prodotti non sono disponibili.')
      .appendTo(contenitore);
  }
}

function mostraErroreConferma(messaggio) {
  $('#conferma-ordine').empty().addClass('conferma-errore').text(messaggio);
}

function formattaPrezzoConferma(valore) {
  return Number(valore || 0).toLocaleString('it-IT', { style: 'currency', currency: 'EUR' });
}
