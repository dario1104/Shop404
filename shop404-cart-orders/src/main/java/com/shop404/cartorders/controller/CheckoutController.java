package com.shop404.cartorders.controller;
import com.shop404.cartorders.dto.response.OrderResponse; import com.shop404.cartorders.service.*; import com.shop404.cartorders.xml.OrderXmlWriter;
import java.util.UUID; import org.springframework.http.*; import org.springframework.web.bind.annotation.*; import jakarta.servlet.http.HttpServletRequest;
@RestController @RequestMapping("/api/checkout") @CrossOrigin(origins = "${shop404.frontend.origin:http://localhost:8080}", allowCredentials = "true")
public class CheckoutController {
 private final CheckoutService checkoutService; private final OrderXmlWriter writer;
 public CheckoutController(CheckoutService checkoutService){this.checkoutService=checkoutService;this.writer=new OrderXmlWriter();}
 @PostMapping(produces=MediaType.APPLICATION_XML_VALUE)
 public ResponseEntity<String> checkout(@CookieValue(value="anonCartId",required=false) String cookie,HttpServletRequest request){UUID oldKey=parse(cookie);UUID next=UUID.randomUUID();OrderResponse order=checkoutService.checkout(oldKey,next);var c=ResponseCookie.from("anonCartId",next.toString()).httpOnly(true).sameSite("Lax").path("/").secure(request.isSecure()).build();return ResponseEntity.ok().contentType(MediaType.APPLICATION_XML).header(HttpHeaders.SET_COOKIE,c.toString()).body(writer.toXml(order));}
 private UUID parse(String key){try{return UUID.fromString(key);}catch(Exception e){throw new IllegalArgumentException("Cookie anonCartId mancante o non valido");}}
}
