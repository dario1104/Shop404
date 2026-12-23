package com.shop404.cartorders.entity;
import jakarta.persistence.*; import java.math.BigDecimal;
@Entity @Table(name="order_items") public class OrderItem {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="order_id",nullable=false) private Order order;
 @Column(name="product_id",nullable=false) private Long productId;
 @Column(name="product_name",nullable=false,length=200) private String productName;
 @Column(name="unit_price",nullable=false,precision=12,scale=2) private BigDecimal unitPrice;
 @Column(length=255) private String image;
 @Column(nullable=false) private int quantity;
 @Column(name="line_total",nullable=false,precision=12,scale=2) private BigDecimal lineTotal;
 protected OrderItem() {} public OrderItem(long id,String name,BigDecimal price,String image,int qty){productId=id;productName=name;unitPrice=price;this.image=image;quantity=qty;lineTotal=price.multiply(BigDecimal.valueOf(qty));}
 void setOrder(Order o){order=o;} public Long getId(){return id;} public Long getProductId(){return productId;} public String getProductName(){return productName;} public BigDecimal getUnitPrice(){return unitPrice;} public String getImage(){return image;} public int getQuantity(){return quantity;} public BigDecimal getLineTotal(){return lineTotal;}
}
