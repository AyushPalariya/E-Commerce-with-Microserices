package com.example.ProductService.Controller;

import com.example.ProductService.Dto.Product;
import com.example.ProductService.Entities.Gender;
import com.example.ProductService.Service.HomeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.util.List;
@RestController
@RequestMapping("/home")
@Validated
@Tag(name = "Home APIs",description = "RestApis for managing Home")
public class HomeController {
    @Autowired
    private HomeService homeService;
    //user
    @Operation(summary = "Get new Products that added recently",description = "Take requestParam with default page 0 and size 12")
    @GetMapping("/newProducts")
    public ResponseEntity<Page<Product>> newProducts(@RequestParam(defaultValue = "0") @Min(0) int page,
                                                     @RequestParam(defaultValue = "12") @Positive int size){
        return ResponseEntity.ok(homeService.newProducts(page,size));
    }
    @Operation(summary = "Get products currently marked on sale")
    @GetMapping("/sale")
    public ResponseEntity<Page<Product>> saleProducts(@RequestParam(defaultValue = "0") @Min(0) int page,
                                                       @RequestParam(defaultValue = "12") @Positive int size) {
        return ResponseEntity.ok(homeService.saleProducts(page, size));
    }
    //user
    @Operation(summary = "Get all categories Name")
    @GetMapping("/categories")
    public ResponseEntity<List<String>> getCategory(){
        return ResponseEntity.ok(homeService.getCategories());
    }
    @Operation(summary = "Get all category Products",description = "Required category name in PathVariable and RequestParam with default page 0 and size 12")
    @GetMapping("/category/{category}")
    public ResponseEntity<Page<Product>> getCategoryProducts(@PathVariable @NotBlank String category,
                                                            @RequestParam(defaultValue = "0") @Min(0) int page,
                                                            @RequestParam(defaultValue = "12") @Positive int size){
        return ResponseEntity.ok(homeService.getCategoriesProducts(category,page,size));
    }
    @Operation(summary = "Get all trending Products",description = "Take RequestParam with default page 0 and size 12")
    @GetMapping("/trending")
    public ResponseEntity<Page<Product>> getTrendingProducts(@RequestParam(defaultValue = "0") @Min(0) int page,
                                                             @RequestParam(defaultValue = "12") @Positive int size){
        return ResponseEntity.ok(homeService.trending(page,size));
    }

    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Add recently viewed product in Redis",description = "Required accessToken of user or admin")
    @PostMapping("/recently-viewed/{productId}")
    public ResponseEntity<List<Product>> addRecentlyView(@PathVariable @Positive Long productId,
                                                          @RequestHeader("X-Authenticated-User-Id") @Positive Long userId){
        return ResponseEntity.ok(homeService.addRecentlyProduct(productId,userId));
    }

    @Operation(summary = "get recently viewed Products in list from Redis",description = "Required accessToken of user Or Admin")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/recently-viewed")
    public ResponseEntity<List<Product>> getRecentlyView(@RequestHeader("X-Authenticated-User-Id") @Positive Long userId){
        return ResponseEntity.ok(homeService.getRecentlyView(userId));
    }
    @Operation(summary = "Get Gender based products", description = "Returns gender based products from the database in pages; results are cached in Redis.")
    @GetMapping("/gender-category")
    public ResponseEntity<Page<Product>> getGenderBasedProducts(
            @RequestParam @Pattern(regexp = "(?i)^(MALE|FEMALE|UNISEX|BOYS|GIRLS)$") String gender,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "12") @Positive int size) {
        return ResponseEntity.ok(homeService.getGenderProducts(Gender.valueOf(gender.toUpperCase()), page, size));
    }

}
