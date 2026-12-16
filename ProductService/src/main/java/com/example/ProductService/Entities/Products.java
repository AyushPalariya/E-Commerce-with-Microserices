package com.example.ProductService.Entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.UpdateTimestamp;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Data
@NoArgsConstructor
@Entity
@Table(name = "products", indexes = {
        @Index(name = "idx_products_category", columnList = "category"),
        @Index(name = "idx_products_gender", columnList = "gender"),
        @Index(name = "idx_products_on_sale", columnList = "on_sale"),
        @Index(name = "idx_products_created", columnList = "created")
})

public class Products implements Serializable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String category;
    private String description;
    private String name;
    @OneToMany(mappedBy = "products", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 50)
    private List<Colors> colors;
    private Double avgRating;
    @Enumerated(value = EnumType.STRING)
    private Gender gender;
    private Long discountPercentage;
    @CreationTimestamp
    private LocalDateTime created;
    @UpdateTimestamp 
    private LocalDateTime updated;
    private Boolean onSale;

}
