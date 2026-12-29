$(document).ready(function () {
  $('#checkout').on('click', function () {
    inviaCheckout(false);
  });
});

function inviaCheckout(accettaModifichePrezzo) {
  var pulsante = $('#checkout').prop('disabled', true).text('Registrazione in corso...');
  var stato = $('#checkout-messaggio').removeClass('checkout-messaggio-errore')
    .text('Stiamo registrando il tuo ordine.')
    .prop('hidden', false);
  var apiBaseUrl = ($('meta[name="catalog-api-base-url"]').attr('content') || 'http://localhost:8080/api/catalog').replace(/\/catalog\/?$/, '');
  var url = apiBaseUrl + '/checkout' + (accettaModifichePrezzo ? '?accettaModifichePrezzo=true' : '');
  $.post(url, function (xml) {
    var id = $(xml).find('ordine').first().attr('id');
    window.location.href = id ? 'conferma.html?id=' + encodeURIComponent(id) : 'conferma.html';
  }, 'xml')
    .fail(function (xhr) {
      if (xhr.status === 409 && !accettaModifichePrezzo
          && $(xhr.responseXML).find('codice').first().text() === 'PREZZI_MODIFICATI') {
        chiediConfermaNuoviPrezzi(xhr.responseXML);
        return;
      }
      var messaggio = $(xhr.responseXML).find('messaggio').first().text() || 'Impossibile completare l’ordine. Riprova.';
      pulsante.prop('disabled', false).text('Concludi ordine');
      stato.addClass('checkout-messaggio-errore').text(messaggio);
      window.alert(messaggio);
      if (xhr.status === 400 || xhr.status === 409) {
        pulsante.prop('disabled', true);
        caricaCarrello();
      }
    });
}

function chiediConfermaNuoviPrezzi(doc) {
  var righe = $(doc).find('variazione').map(function () {
    var variazione = $(this);
    return variazione.find('nome').first().text() + ': '
      + formattaPrezzo(Number(variazione.find('prezzoPrecedente').first().text())) + ' → '
      + formattaPrezzo(Number(variazione.find('prezzoAttuale').first().text()));
  }).get();
  var messaggio = 'Attenzione: alcuni prezzi sono cambiati dopo l’ultimo aggiornamento del carrello.\n\n'
    + righe.join('\n')
    + '\n\nTotale visualizzato: ' + formattaPrezzo(Number($(doc).find('totalePrecedente').first().text()))
    + '\nNuovo totale: ' + formattaPrezzo(Number($(doc).find('totaleAttuale').first().text()))
    + '\n\nContinuare l’ordine con i nuovi prezzi?';
  if (window.confirm(messaggio)) {
    inviaCheckout(true);
    return;
  }
  $('#checkout').prop('disabled', false).text('Concludi ordine');
  $('#checkout-messaggio').removeClass('checkout-messaggio-errore')
    .text('Checkout annullato: il carrello è stato aggiornato con i nuovi prezzi.')
    .prop('hidden', false);
  caricaCarrello();
}
