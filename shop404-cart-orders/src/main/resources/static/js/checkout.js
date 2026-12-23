$(document).ready(function () {
  $('#checkout').on('click', function () {
    var pulsante = $(this).prop('disabled', true).text('Registrazione in corso...');
    var stato = $('#checkout-messaggio').removeClass('checkout-messaggio-errore')
      .text('Stiamo registrando il tuo ordine.')
      .prop('hidden', false);
    var apiBaseUrl = ($('meta[name="catalog-api-base-url"]').attr('content') || 'http://localhost:8080/api/catalog').replace(/\/catalog\/?$/, '');
    $.ajax({ url: apiBaseUrl + '/checkout', method: 'POST', dataType: 'xml', xhrFields: { withCredentials: true } })
      .done(function (xml) {
        var ordine = new XMLSerializer().serializeToString(xml);
        sessionStorage.setItem('shop404-last-order', ordine);
        var id = $(xml).find('ordine').first().attr('id');
        window.location.href = id ? 'conferma.html?id=' + encodeURIComponent(id) : 'conferma.html';
      })
      .fail(function (xhr) {
        pulsante.prop('disabled', false).text('Concludi ordine');
        var messaggio = $(xhr.responseXML).find('messaggio').first().text() || 'Impossibile completare l’ordine. Riprova.';
        stato.addClass('checkout-messaggio-errore').text(messaggio);
        if (xhr.status === 400 && /non disponibili/i.test(messaggio)) {
          window.setTimeout(function () { window.location.href = 'carrello.html'; }, 1200);
        }
      });
  });
});
