$(function () {
  var apiBaseUrl = ($('meta[name="catalog-api-base-url"]').attr('content') || 'http://localhost:8080/api/catalog').replace(/\/catalog\/?$/, '');
  var stato = $('#stato-ordini');
  var elenco = $('#elenco-ordini');

  // UUID fixo single-user:.functions across diversi origins
  function getCartId() {
    return '00000000-0000-4000-8000-000000000001';
  }

  function aggiornaContatoreCarrello() {
    $.ajax({
      url: apiBaseUrl + '/cart',
      dataType: 'xml',
      headers: { 'X-Cart-Id': getCartId() }
    }).done(function (xml) {
      var totale = 0;
      $(xml).find('carrello > elemento').each(function () {
        totale += parseInt($(this).find('quantita').text(), 10) || 0;
      });
      $('#contatore-carrello').text(totale);
    });
  }

  aggiornaContatoreCarrello();
  caricaOrdini();

  function caricaOrdini() {
    stato.removeClass('ordini-stato-errore').text('Caricamento dello storico ordini...').show();
    elenco.empty();

    $.ajax({
      url: apiBaseUrl + '/orders',
      method: 'GET',
      dataType: 'xml'
    }).done(function (xml) {
      var ordini = $(xml).find('ordini > ordine');
      stato.hide();

      if (!ordini.length) {
        mostraStoricoVuoto();
        return;
      }

      ordini.each(function () {
        elenco.append(creaSchedaOrdine($(this)));
      });
    }).fail(function (xhr) {
      var messaggio = messaggioErrore(xhr);
      stato.empty()
        .addClass('ordini-stato-errore')
        .append($('<span>').text(messaggio || 'Lo storico ordini non è al momento disponibile.'))
        .append($('<button>').attr('type', 'button').addClass('ordini-riprova').text('Riprova').on('click', caricaOrdini))
        .show();
    });
  }

  function mostraStoricoVuoto() {
    var vuoto = $('<section>').addClass('ordini-vuoto');
    $('<h3>').text('Non hai ancora effettuato ordini').appendTo(vuoto);
    $('<p>').text('Quando completerai un acquisto, troverai qui il riepilogo e i prodotti ordinati.').appendTo(vuoto);
    $('<a>').attr('href', 'index.html').addClass('pulsante ordini-vuoto-azione').text('Scopri il catalogo').appendTo(vuoto);
    elenco.append(vuoto);
  }

  function creaSchedaOrdine(ordine) {
    var id = ordine.attr('id') || '';
    var scheda = $('<article>').addClass('ordine-card');
    var intestazione = $('<header>').addClass('ordine-card-testata').appendTo(scheda);
    var riepilogo = $('<div>').addClass('ordine-riepilogo').appendTo(intestazione);
    var dettagli = $('<div>').addClass('ordine-dettagli').appendTo(intestazione);

    $('<p>').addClass('ordine-etichetta').text('Ordine #' + id).appendTo(riepilogo);
    $('<span>').addClass('ordine-stato').text(formattaStato(ordine.find('stato').first().text())).appendTo(riepilogo);
    $('<p>').addClass('ordine-data').text(formattaData(ordine.find('data').first().text())).appendTo(dettagli);
    $('<span>').addClass('ordine-totale-etichetta').text('Totale').appendTo(dettagli);
    $('<strong>').addClass('ordine-totale').text(formattaPrezzo(ordine.find('totale').first().text())).appendTo(dettagli);

    var contenuto = $('<div>').addClass('ordine-card-contenuto').appendTo(scheda);
    $('<h3>').addClass('ordine-prodotti-titolo').text('Prodotti acquistati').appendTo(contenuto);
    var elementi = ordine.find('elementi > elemento');
    var lista = $('<ul>').addClass('ordine-elementi').appendTo(contenuto);

    elementi.each(function () {
      lista.append(creaRigaProdotto($(this)));
    });

    if (!elementi.length) {
      $('<p>').addClass('ordine-senza-prodotti').text('I dettagli dei prodotti non sono disponibili.').appendTo(lista);
    }

    return scheda;
  }

  function creaRigaProdotto(elemento) {
    var idProdotto = Number(elemento.find('idProdotto').first().text());
    var quantita = Number(elemento.find('quantita').first().text());
    var riga = $('<li>').addClass('ordine-elemento');
    var descrizione = $('<div>').addClass('ordine-elemento-descrizione').appendTo(riga);
    var nome = elemento.find('nome').first().text().trim();

    $('<strong>').text(nome || 'Prodotto').appendTo(descrizione);
    $('<span>').text('Quantità: ' + (Number.isInteger(quantita) && quantita > 0 ? quantita : '—')).appendTo(descrizione);
    $('<span>').addClass('ordine-elemento-subtotale')
      .text(formattaPrezzo(elemento.find('subtotale').first().text()))
      .appendTo(riga);

    var valido = Number.isSafeInteger(idProdotto) && idProdotto > 0 && Number.isInteger(quantita) && quantita > 0;
    var pulsante = $('<button>').attr('type', 'button').addClass('ordine-aggiungi')
      .text('Aggiungi al carrello').prop('disabled', !valido).appendTo(riga);
    var feedback = $('<span>').addClass('ordine-elemento-feedback').attr('role', 'status').appendTo(riga);

    pulsante.on('click', function () {
      pulsante.prop('disabled', true).text('Aggiunta...');
      feedback.removeClass('ordine-feedback-errore').text('');

      $.ajax({
        url: apiBaseUrl + '/cart/items',
        method: 'POST',
        contentType: 'application/json',
        dataType: 'xml',
        headers: { 'X-Cart-Id': getCartId() },
        data: JSON.stringify({ productId: idProdotto, quantity: quantita })
      }).done(function () {
        feedback.text('Aggiunto al carrello.');
        aggiornaContatoreCarrello();
      }).fail(function (xhr) {
        feedback.addClass('ordine-feedback-errore')
          .text(messaggioErrore(xhr) || 'Non è stato possibile aggiungere il prodotto.');
      }).always(function () {
        pulsante.prop('disabled', false).text('Aggiungi al carrello');
      });
    });

    return riga;
  }

  function messaggioErrore(xhr) {
    return xhr.responseXML ? $(xhr.responseXML).find('messaggio').first().text().trim() : '';
  }
});

function formattaPrezzo(valore) {
  var prezzo = Number(valore);
  return Number.isFinite(prezzo)
    ? prezzo.toLocaleString('it-IT', { style: 'currency', currency: 'EUR' })
    : '—';
}

function formattaData(valore) {
  var parti = /^(\d{4})-(\d{2})-(\d{2})(?:T(\d{2}):(\d{2})(?::(\d{2}))?)?$/.exec((valore || '').trim());
  if (!parti) return valore || 'Data non disponibile';

  var data = new Date(Number(parti[1]), Number(parti[2]) - 1, Number(parti[3]),
    Number(parti[4] || 0), Number(parti[5] || 0), Number(parti[6] || 0));
  if (Number.isNaN(data.getTime())) return 'Data non disponibile';

  return data.toLocaleString('it-IT', {
    day: 'numeric',
    month: 'long',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit'
  });
}

function formattaStato(valore) {
  var stati = {
    COMPLETED: 'Completato',
    CONFIRMED: 'Confermato',
    CREATED: 'Confermato',
    PENDING: 'In elaborazione',
    CANCELLED: 'Annullato',
    CANCELED: 'Annullato'
  };
  var stato = (valore || '').trim();
  return stati[stato.toUpperCase()] || stato || 'Stato non disponibile';
}
