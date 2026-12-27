// Helper condivisi tra le pagine Shop404: vanno inclusi prima degli script di pagina.
var apiBaseUrl = ($('meta[name="catalog-api-base-url"]').attr('content') || 'http://localhost:8080/api/catalog').replace(/\/catalog\/?$/, '');

function formattaPrezzo(valore) {
  var prezzo = Number(valore);
  return Number.isFinite(prezzo)
    ? prezzo.toLocaleString('it-IT', { style: 'currency', currency: 'EUR' })
    : '—';
}
