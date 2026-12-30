var articoliCarrello = [];

$(document).ready(function () {
  caricaCarrello();
});

function caricaCarrello() {
  $.get(cartApiBaseUrl, function (xml) {
    articoliCarrello = [];

    $(xml).find('carrello > elemento').each(function () {
      var elemento = $(this);

      articoliCarrello.push({
        id: elemento.find('idProdotto').text(),
        nome: elemento.find('nome').text(),
        prezzo: parseFloat(elemento.find('prezzoUnitario').text()),
        quantita: parseInt(elemento.find('quantita').text(), 10),
        immagine: elemento.find('immagine').text(),
        disponibile: elemento.find('disponibile').text() !== 'false'
      });
    });

    mostraCarrello();
  }, 'xml').fail(function () {
    articoliCarrello = [];
    $('#avviso-disponibilita').remove();
    $('#checkout').prop('disabled', true);
    $('#checkout-panel').prop('hidden', true);
    mostraNotificaCarrello('Il carrello non è disponibile. Riprova tra poco.', true);
    $('#contenuto-carrello').addClass('stato-carrello-vuoto').text('Carrello temporaneamente non disponibile. Riprova tra poco.');
    $('#totale-carrello').empty().hide();
  });
}

function mostraCarrello() {
  var contenitore = $('#contenuto-carrello');

  contenitore.empty();

  if (articoliCarrello.length === 0) {
    contenitore.addClass('stato-carrello-vuoto').text('Il tuo carrello è vuoto');
    $('#checkout-panel').prop('hidden', true);
    $('#totale-carrello').empty().hide();
    $('#checkout').prop('disabled', true);
    return;
  }

  contenitore.removeClass('stato-carrello-vuoto');
  $('#checkout-panel').prop('hidden', false);
  $('#totale-carrello').show();
  var articoliNonDisponibili = articoliCarrello.filter(function (articolo) { return !articolo.disponibile; });
  $('#checkout').prop('disabled', articoliNonDisponibili.length > 0);
  $('#avviso-disponibilita').remove();
  if (articoliNonDisponibili.length > 0) {
    $('<p>').attr('id', 'avviso-disponibilita').attr('role', 'alert').addClass('stato').text('Alcuni prodotti non sono disponibili. Rimuovili dal carrello per procedere; puoi riprovare dopo una loro riattivazione.').prependTo(contenitore);
    $('#checkout-messaggio').removeClass('checkout-messaggio-errore')
      .text('Rimuovi i prodotti non disponibili per poter confermare l’ordine.')
      .prop('hidden', false);
  } else {
    $('#checkout-messaggio').empty().prop('hidden', true).removeClass('checkout-messaggio-errore');
  }

  var tabella = $('<table>').addClass('tabella-carrello');
  var intestazione = $('<thead>').appendTo(tabella);
  var rigaIntestazione = $('<tr>').appendTo(intestazione);

  $('<th>').text('Prodotto').appendTo(rigaIntestazione);
  $('<th>').text('Prezzo unitario').appendTo(rigaIntestazione);
  $('<th>').text('Quantità').appendTo(rigaIntestazione);
  $('<th>').text('Subtotale').appendTo(rigaIntestazione);
  $('<th>').text('Azioni').appendTo(rigaIntestazione);

  var corpo = $('<tbody>').appendTo(tabella);

  $.each(articoliCarrello, function (indice, articolo) {
    corpo.append(creaRigaArticolo(articolo));
  });

  tabella.appendTo(contenitore);
  aggiornaTotale();
}

function creaRigaArticolo(articolo) {
  var riga = $('<tr>').attr('data-id', articolo.id);
  if (!articolo.disponibile) riga.addClass('prodotto-non-disponibile');
  var cellaProdotto = $('<td>').appendTo(riga);
  var contenutoProdotto = $('<div>').addClass('cella-prodotto').appendTo(cellaProdotto);

  var immagineProdotto = immagineUrl(articolo.immagine);
  $('<img>')
    .attr('src', immagineProdotto)
    .attr('alt', articolo.nome)
    .addClass('miniatura')
    .appendTo(contenutoProdotto);

  $('<span>').text(articolo.nome).appendTo(contenutoProdotto);
  if (!articolo.disponibile) $('<strong>').addClass('badge-non-disponibile').text('Non disponibile').appendTo(contenutoProdotto);
  $('<td>').text(formattaPrezzo(articolo.prezzo)).appendTo(riga);

  var cellaQuantita = $('<td>').appendTo(riga);
  var controlliQuantita = $('<div>').addClass('controlli-quantita').appendTo(cellaQuantita);
  $('<span>').addClass('feedback-azione').attr('role', 'status').appendTo(cellaQuantita);
  var campoQuantita = $('<input>')
    .attr('type', 'number')
    .attr('min', '1')
    .attr('step', '1')
    .addClass('campo-quantita')
    .val(articolo.quantita)
    .appendTo(controlliQuantita);

  function cambiaValoreInAttesa(delta) {
    var valore = Number(campoQuantita.val());

    if (!Number.isInteger(valore) || valore < 1) {
      valore = articolo.quantita;
    }

    var nuovaQuantita = Math.max(1, valore + delta);
    campoQuantita.val(nuovaQuantita);
    applicaQuantita(nuovaQuantita);
  }

  function applicaQuantita(nuovaQuantita) {
    if (!Number.isInteger(nuovaQuantita) || nuovaQuantita < 1) {
      campoQuantita.val(articolo.quantita);
      riga.find('.feedback-azione').addClass('feedback-azione-errore').text('Inserisci una quantità maggiore di zero.');
      return false;
    }

    riga.find('.feedback-azione').empty().removeClass('feedback-azione-errore');
    articolo.quantita = nuovaQuantita;
    campoQuantita.val(nuovaQuantita);
    riga.find('.subtotale').text(formattaPrezzo(articolo.prezzo * articolo.quantita));
    aggiornaTotale();
    aggiornamentoCarrello(articolo, nuovaQuantita);
    return true;
  }

  $('<button>')
    .attr('type', 'button')
    .attr('aria-label', 'Diminuisci quantità')
    .addClass('pulsante-quantita')
    .text('−')
    .on('click', function () {
      cambiaValoreInAttesa(-1);
    })
    .prependTo(controlliQuantita);

  $('<button>')
    .attr('type', 'button')
    .attr('aria-label', 'Aumenta quantità')
    .addClass('pulsante-quantita')
    .text('+')
    .on('click', function () {
      cambiaValoreInAttesa(1);
    })
    .appendTo(controlliQuantita);

  $('<button>')
    .attr('type', 'button')
    .addClass('pulsante pulsante-secondario pulsante-aggiorna-quantita')
    .text('Aggiorna quantità')
    .on('click', function () {
      applicaQuantita(Number(campoQuantita.val()));
    })
    .appendTo(controlliQuantita);

  $('<td>')
    .addClass('subtotale')
    .text(formattaPrezzo(articolo.prezzo * articolo.quantita))
    .appendTo(riga);

  var cellaAzioni = $('<td>').appendTo(riga);

  $('<button>')
    .attr('type', 'button')
    .addClass('pulsante pulsante-rimuovi')
    .text('Rimuovi')
    .on('click', function () {
      rimuoviArticolo(articolo);
    })
    .appendTo(cellaAzioni);

  return riga;
}

function aggiornamentoCarrello(articolo, nuovaQuantita) {
  $.ajax({
    url: cartApiBaseUrl + '/items/' + encodeURIComponent(articolo.id),
    method: 'PUT',
    contentType: 'application/json',
    dataType: 'xml',
    data: JSON.stringify({ quantita: nuovaQuantita })
  }).fail(function (xhr) {
    var messaggio = $(xhr.responseXML).find('messaggio').first().text();
    var prodottoNonDisponibile = (xhr.status === 400 || xhr.status === 404)
      && /non disponibile|esaurit|non trovato|quantità insufficiente/i.test(messaggio);
    if (prodottoNonDisponibile) {
      articolo.disponibile = false;
      caricaCarrello();
      return;
    }
    mostraNotificaCarrello(messaggio || 'Impossibile aggiornare la quantità.', true);
    caricaCarrello();
  });
}

function rimuoviArticolo(articolo) {
  $.ajax({
    url: cartApiBaseUrl + '/items/' + encodeURIComponent(articolo.id),
    method: 'DELETE'
  }).done(function () {
    articoliCarrello = $.grep(articoliCarrello, function (elemento) {
      return elemento.id !== articolo.id;
    });
    mostraCarrello();
  }).fail(function (xhr) {
    var messaggio = $(xhr.responseXML).find('messaggio').first().text();
    mostraNotificaCarrello(messaggio || 'Impossibile rimuovere il prodotto dal carrello.', true);
  });
}

function aggiornaTotale() {
  var totale = 0;

  $.each(articoliCarrello, function (indice, articolo) {
    totale = totale + articolo.prezzo * articolo.quantita;
  });

  $('#totale-carrello')
    .empty()
    .append($('<span>').addClass('totale-etichetta').text('Totale complessivo'))
    .append($('<strong>').addClass('totale-importo').text(formattaPrezzo(totale)));
}
