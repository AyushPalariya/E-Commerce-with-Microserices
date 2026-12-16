package com.example.ProductService.Controller;

import com.example.ProductService.Dto.Product;
import com.example.ProductService.Dto.VerifyProduct;
import com.example.ProductService.Entities.Products;
import com.example.ProductService.Service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.annotations.Parameter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/products")
@Tag(name = "Products APIs",description = "RestApis for managing Products")
@Slf4j
public class ProductController{
    @Autowired
    private ProductService productService;

    //admin
    @Operation(summary = "Add products from JSON",description = "Admin only; provide a JSON array. Each color must include an image URL.")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping(value = "/add", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<Product>> addProduct(@RequestBody List<Product> product){
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.addProduct(product));
    }
    @Operation(summary = "Get all Products ",description = "You can also use filtering here")
    @GetMapping("/getAll")
    public ResponseEntity<Page<Product>> getAll
            (@RequestParam(required = false) String search,
                    @RequestParam(required = false) Double averageRating,
                    @RequestParam(required = false) String gender,
                    @RequestParam(required = false) Boolean onSale,
                    @RequestParam(required = false) String color,
                    @RequestParam(required = false) String product_size,
                    @RequestParam(required = false) Double minPrice,
                    @RequestParam(required = false) Double maxPrice,
                    @ParameterObject @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable){
        return ResponseEntity.status(HttpStatus.OK).
                body(productService.getAllProducts(search,averageRating,gender,onSale,color,product_size,minPrice,maxPrice,pageable));
    }


    @Operation(summary = "Get Product by id",description = "Give id as a PathVariable")
    @GetMapping("/get/{id}")
    public ResponseEntity<Product> getProduct(@PathVariable Long id){
        return ResponseEntity.status(HttpStatus.OK).body(productService.getProduct(id));
    }
    //admin
    @Operation(summary = "Update Product by Id",description = "Give accessToken of admin in Authorization",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    description = "Product fields to update. To update images without replacing generated color and size IDs, send colorImages as a list of {colorId, images} objects.",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "Update Product",
                                    value = """
                {
                    "description": "Premium cotton casual shirt",
                    "category": "Men",
                    "name": "Casual Shirt",
                    "avgRating": 4.5,
                    "gender": "MALE",
                    "discountPercentage": 20,
                    "colors": [
                        {
                            "color": "Black",
                            "colorOrderSequence": 1,
                            "sizes": [
                                { "size": "L", "amount": 1499.0 },
                                { "size": "M", "amount": 1399.0 }
                            ]
                        }
                    ]
                }
                """
                            )
                    ))
    )
    @SecurityRequirement(name = "bearerAuth")
    @PatchMapping("/update/{id}")
    public ResponseEntity<Product> updateProduct(@PathVariable Long id, @RequestBody Map<String,Object> mp){
        return new ResponseEntity<>(productService.updateProduct(id,mp),HttpStatus.OK);
    }
    //admin
    @Operation(summary = "Set a product color image using its cloud URL and optionally rename the color")
    @SecurityRequirement(name = "bearerAuth")
    @PatchMapping(value = "/update/image/{productId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String,String>> updateImage(
            @PathVariable Long productId,
            @RequestParam Long colorId,
            @RequestParam String colorName,
            @RequestParam(required = false) String newColorName,
            @RequestBody Map<String, String> request) {
        return ResponseEntity.ok(productService.updateImage(productId, colorId, colorName, newColorName,
                request == null ? null : request.get("imageUrl")));
    }
    //admin
    @Operation(summary = "Delete all Products",description = "Give accessToken of admin in Authorization")
    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/deleteAll")
    public ResponseEntity<Void> deleteAll(){
        productService.deleteAll();
        return ResponseEntity.noContent().build();
    }
    //admin
    @Operation(summary = "Delete Products",description = "Give ids as a list and give accessToken of admin in Authorization")
    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/delete")
    public ResponseEntity<Map<String ,String>> delete(@RequestBody List<Long> id){
        return new ResponseEntity<>(productService.deleteProduct(id),HttpStatus.OK);
    }
    //admin
    @Operation(summary = "clear cache")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/deleteCache")
    public ResponseEntity<Void> deleteCacheData(){
        productService.clearProductCache();
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
    @Operation(summary = "Order Service call this Api internally")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/bulk")
    public ResponseEntity<List<Product>> getProductwithIds(@RequestBody List<Long> ids){
        return ResponseEntity.ok().body(productService.getAllProductsById(ids));
    }
    @Operation(summary = "Inventory Service call internally this api")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/verify")
    public ResponseEntity<List<VerifyProduct>> verifyFromInventory(@RequestBody List<VerifyProduct> products){
        return new ResponseEntity<>(productService.verify(products),HttpStatus.OK);
    }
}
