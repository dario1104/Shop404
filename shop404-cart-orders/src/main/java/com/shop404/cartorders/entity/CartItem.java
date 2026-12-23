package com.shop404.cartorders.entity;
import jakarta.persistence.*; import java.math.BigDecimal;
@Entity @Table(name="cart_items",uniqueConstraints=@UniqueConstraint(name="uq_cart_product",columnNames={"cart_id","product_id"})) public class CartItem {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="cart_id",nullable=false) private Cart cart;
 @Column(name="product_id",nullable=false) private Long productId;
 @Column(name="product_name",nullable=false,length=200) private String productName;
 @Column(name="unit_price",nullable=false,precision=12,scale=2) private BigDecimal unitPrice;
 @Column(length=255) private String image;
 @Column(nullable=false) private int quantity;
 protected CartItem() {} public CartItem(long id,String name,BigDecimal price,String image,int qty){productId=id;productName=name;unitPrice=price;this.image=image;quantity=qty;}
 void setCart(Cart c){cart=c;} public Long getId(){return id;} public Long getProductId(){return productId;} public String getProductName(){return productName;} public BigDecimal getUnitPrice(){return unitPrice;} public String getImage(){return image;} public int getQuantity(){return quantity;} public void setQuantity(int q){quantity=q;} public void refreshSnapshot(String name,BigDecimal price,String image){this.productName=name;this.unitPrice=price;this.image=image;}
}
