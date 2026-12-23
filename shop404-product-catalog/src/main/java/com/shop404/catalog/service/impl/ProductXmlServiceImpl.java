package com.shop404.catalog.service.impl;

import com.shop404.catalog.model.Category;
import com.shop404.catalog.model.Product;
import com.shop404.catalog.service.ProductXmlService;
import com.shop404.catalog.xml.CatalogXml;
import com.shop404.catalog.xml.JaxbXmlCodec;
import java.util.List;

public class ProductXmlServiceImpl implements ProductXmlService {
    @Override public String productsXml(String category, List<Product> products) {
        CatalogXml.Products xml = new CatalogXml.Products(category);
        products.stream().map(CatalogXml.ProductData::new).forEach(xml::add);
        return JaxbXmlCodec.marshal(xml);
    }
    @Override public String productXml(Product product) {
        return JaxbXmlCodec.marshal(new CatalogXml.ProductData(product));
    }
    @Override public String categoriesXml(List<Category> categories) {
        CatalogXml.Categories xml = new CatalogXml.Categories();
        categories.stream().map(CatalogXml.CategoryData::new).forEach(xml::add);
        return JaxbXmlCodec.marshal(xml);
    }
}
