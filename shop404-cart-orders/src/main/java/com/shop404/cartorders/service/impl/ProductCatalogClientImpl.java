package com.shop404.cartorders.service.impl;

import com.shop404.cartorders.service.ProductCatalogClient;
import com.shop404.cartorders.exception.CatalogUnavailableException;
import java.time.Duration;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

@Service
public class ProductCatalogClientImpl implements ProductCatalogClient {
    private final WebClient client;
    public ProductCatalogClientImpl(WebClient catalogWebClient){client=catalogWebClient;}
    @Override public String getRandomProductsXml(String category,int limit){
        if(category==null||category.isBlank()||limit<0) throw new IllegalArgumentException("Categoria o limite non valido");
        try { return client.get().uri(uri->{var builder=uri.path("/api/products/random").queryParam("category",category); if(limit>0) builder.queryParam("limit",limit); return builder.build();})
          .accept(MediaType.APPLICATION_XML).retrieve().bodyToMono(String.class).block(Duration.ofSeconds(8)); }
        catch(WebClientResponseException e){if(e.getStatusCode().value()==400)throw new IllegalArgumentException("Categoria o limite non valido");if(e.getStatusCode().value()==404) throw new com.shop404.cartorders.exception.NotFoundException("Categoria o catalogo non trovato"); throw new CatalogUnavailableException("Catalogo non disponibile",e);}
        catch(RuntimeException e){if(e instanceof IllegalArgumentException || e instanceof com.shop404.cartorders.exception.NotFoundException) throw e; throw new CatalogUnavailableException("Catalogo non disponibile",e);}
    }
    @Override public String getProductXml(long productId){
        if(productId<1) throw new IllegalArgumentException("ID prodotto non valido");
        try {return client.get().uri("/api/products/{id}",productId).accept(MediaType.APPLICATION_XML).retrieve().bodyToMono(String.class).block(Duration.ofSeconds(8));}
        catch(WebClientResponseException e){if(e.getStatusCode().value()==404)throw new com.shop404.cartorders.exception.NotFoundException("Prodotto non trovato");throw new CatalogUnavailableException("Catalogo non disponibile",e);}
        catch(RuntimeException e){throw new CatalogUnavailableException("Catalogo non disponibile",e);}
    }
    @Override public String getCategoriesXml(){try{return client.get().uri("/api/categories").accept(MediaType.APPLICATION_XML).retrieve().bodyToMono(String.class).block(Duration.ofSeconds(8));}catch(RuntimeException e){throw new CatalogUnavailableException("Catalogo non disponibile",e);}}
}
