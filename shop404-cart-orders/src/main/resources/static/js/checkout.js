$(document).ready(function () {
  $('#checkout').on('click', function () {
    var pulsante = $(this).prop('disabled', true).text('Registrazione in corso...');
    var stato = $('#checkout-messaggio').removeClass('checkout-messaggio-errore')
      .text('Stiamo registrando il tuo ordine.')
      .prop('hidden', false);
    var apiBaseUrl = ($('meta[name="catalog-api-base-url"]').attr('content') || 'http://localhost:8080/api/catalog').replace(/\/catalog\/?$/, '');
    $.ajax({
      url: apiBaseUrl + '/checkout',
      method: 'POST',
      dataType: 'xml',
      headers: { 'X-Cart-Id': getCartId() }
    })
      .done(function (xml, textStatus, xhr) {
        var newCartId = xhr.getResponseHeader('X-Cart-Id');
        if (newCartId) setCartId(newCartId);
        var ordine = new XMLSerializer().serializeToString(xml);
        sessionStorage.setItem('shop404-last-order', ordine);
        var id = $(xml).find('ordine').first().attr('id');
        window.location.href = id ? 'conferma.html?id=' + encodeURIComponent(id) : 'conferma.html';
      })
      .fail(function (xhr) {
        var messaggio = $(xhr.responseXML).find('messaggio').first().text() || 'Impossibile completare l’ordine. Riprova.';
        pulsante.prop('disabled', false).text('Concludi ordine');
        stato.addClass('checkout-messaggio-errore').text(messaggio);
        window.alert(messaggio);
        if (xhr.status === 400) {
          pulsante.prop('disabled', true);
          caricaCarrello();
        }
      });
  });
});
