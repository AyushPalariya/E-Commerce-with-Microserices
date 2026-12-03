package com.example.ProductService.Service;

import com.example.ProductService.Dto.Product;
import com.example.ProductService.Entities.Colors;
import com.example.ProductService.Entities.Gender;
import com.example.ProductService.Entities.Products;
import com.example.ProductService.Entities.Sizes;
import com.example.ProductService.ExceptionHandle.BadRequestException;
import com.example.ProductService.Repository.ProductRepo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceImageUpdateTests {
    @Mock
    private ProductRepo productRepo;

    @InjectMocks
    private ProductService productService;

    private Products product;
    private Colors color;
    private Sizes size;

    @BeforeEach
    void setUp() {
        product = new Products();
        product.setId(10L);
        product.setCategory("Shirts");
        product.setDescription("Cotton shirt");
        product.setName("Classic Shirt");
        product.setGender(Gender.MALE);
        product.setColors(new ArrayList<>());

        color = new Colors();
        color.setId(21L);
        color.setColor("Black");
        color.setColorOrderSequence(1L);
        color.setImages("old-image.jpg");
        color.setProducts(product);
        color.setSizes(new ArrayList<>());

        size = new Sizes();
        size.setId(31L);
        size.setSize("M");
        size.setAmount(100.0);
        size.setColors(color);
        color.getSizes().add(size);
        product.getColors().add(color);

        when(productRepo.findById(10L)).thenReturn(Optional.of(product));
    }

    @Test
    void updatesImageWithoutReplacingGeneratedVariantIds() {
        when(productRepo.save(any(Products.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Product updated = productService.updateProduct(10L, Map.of(
                "colorImages", List.of(Map.of("colorId", 21L, "images", "new-image.jpg"))
        ));

        assertEquals("new-image.jpg", color.getImages());
        assertEquals(21L, updated.getColors().get(0).getColorId());
        assertEquals(31L, updated.getColors().get(0).getSizes().get(0).getSizeId());
        verify(productRepo).save(product);
    }

    @Test
    void rejectsColorIdThatDoesNotBelongToProduct() {
        assertThrows(BadRequestException.class, () -> productService.updateProduct(10L, Map.of(
                "colorImages", List.of(Map.of("colorId", 999L, "images", "new-image.jpg"))
        )));

        assertEquals("old-image.jpg", color.getImages());
    }
}