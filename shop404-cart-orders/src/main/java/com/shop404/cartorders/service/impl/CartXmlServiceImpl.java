package com.shop404.cartorders.service.impl;

import com.shop404.cartorders.dto.response.CartResponse;
import com.shop404.cartorders.service.CartXmlService;
import com.shop404.cartorders.xml.CartXml;
import com.shop404.cartorders.xml.JaxbXmlCodec;
import org.springframework.stereotype.Service;

@Service
public class CartXmlServiceImpl implements CartXmlService {
    @Override
    public String toXml(CartResponse cart) {
        return JaxbXmlCodec.marshal(new CartXml(cart));
    }
}
