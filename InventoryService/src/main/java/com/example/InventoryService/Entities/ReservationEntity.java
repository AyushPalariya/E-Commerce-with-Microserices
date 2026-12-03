package com.example.InventoryService.Entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "reserved")
@Data
@NoArgsConstructor
public class ReservationEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long orderId;
    private Long productId;
    @Column(name = "product_name")
    private String productName;
    private String size;
    private String color;
    private Long quantities;
    @Enumerated(EnumType.STRING)
    private Status status;
    private LocalDateTime expiredAt;
    private Boolean paymentStarted = false;

    public ReservationEntity(Long orderId, Long productId, Long quantities,Status status,LocalDateTime expiredAt) {
        this.orderId = orderId;
        this.productId = productId;
        this.quantities = quantities;
        this.status=status;
        this.expiredAt=expiredAt;
        this.paymentStarted=false;
    }

    public ReservationEntity(Long orderId, Long productId, String size, String color,
                             Long quantities, Status status, LocalDateTime expiredAt) {
        this(orderId, productId, quantities, status, expiredAt);
        this.size = size;
        this.color = color;
    }

    public ReservationEntity(Long orderId, Long productId, String productName, String size, String color,
                             Long quantities, Status status, LocalDateTime expiredAt) {
        this(orderId, productId, size, color, quantities, status, expiredAt);
        this.productName = productName;
    }
}
