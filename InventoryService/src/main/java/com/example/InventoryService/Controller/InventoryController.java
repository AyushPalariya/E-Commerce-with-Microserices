package com.example.InventoryService.Controller;

import com.example.InventoryService.Dto.Inventory;
import com.example.InventoryService.Dto.InventoryItem;
import com.example.InventoryService.Entities.ReservationEntity;
import com.example.InventoryService.Service.InventoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import java.util.List;

@RestController
@RequestMapping("/inventory")
@Validated
@Tag(name = "Inventory APIs",description = "RestApis for managing Inventory")
public class InventoryController {
    @Autowired
    private InventoryService inventoryService;
    //admin
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Add Inventory but ensure that Product is present or not",description = "Required accessToken of admin")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Inventory added successfully",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    value = """ 
                                            [
                                              {
                                                "name": "Cotton Casual Shirt",
                                                "productId": 1,
                                                "gender": "UNISEX",
                                                "colors": [
                                                  {
                                                    "colorId": 1,
                                                    "color": "Olive Green",
                                                    "images": "https://placehold.co/600x800?text=APH%20Casual%20Shirt%20Olive%20Green",
                                                    "sizes": [
                                                      {
                                                        "sizeId": 1,
                                                        "size": "M",
                                                        "totalQuantity": 38
                                                      },
                                                      {
                                                        "sizeId": 2,
                                                        "size": "L",
                                                        "totalQuantity": 51
                                                      },
                                                      {
                                                        "sizeId": 3,
                                                        "size": "XL",
                                                        "totalQuantity": 39
                                                      },
                                                      {
                                                        "sizeId": 4,
                                                        "size": "XXL",
                                                        "totalQuantity": 49
                                                      }
                                                    ]
                                                  }
                                                ]
                                              }
                                            ]
                                            """
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Something wrong while adding inventory"
            )
    })
    @PostMapping("/add")
    public ResponseEntity<List<Inventory>> add(@NotEmpty @RequestBody List<@NotNull @Valid Inventory> inventory){
        return ResponseEntity.status(HttpStatus.CREATED).body(inventoryService.add(inventory));
    }

    @Operation(summary = "Product Service call this api internally")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/internal/maxSold")
    public ResponseEntity<List<Long>> maxSold(){
        return ResponseEntity.status(HttpStatus.OK).body(inventoryService.maxSold());
    }
    //admin
    @Operation(summary = "Delete inventory item by providing ids as a list in RequestBody also required token of admin" +
            "Or Product Service call internally this api When Products are deleted")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Inventory deleted success"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Required ids"
            )
    })
    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/internal/delete")
    public ResponseEntity<Void> delete(@NotEmpty @RequestBody List<@NotNull @Positive Long> ids){
        inventoryService.delete(ids);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
    //admin
    @Operation(summary = "Inventory delete all data also required accessToken of admin Or Product Service call this api internally")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "All Inventory deleted success"
            )
    })
    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/internal/deleteAll")
    public ResponseEntity<Void> deleteAll(){
        inventoryService.deleteAll();
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
    @Operation(summary = "Order Service call this api internally when placing the Order")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/reserved/{orderId}")
    public ResponseEntity<Void> reservedFromOrder(@PathVariable @Positive Long orderId,
                                                   @NotEmpty @RequestBody List<@NotNull @Valid InventoryItem> items){
        inventoryService.reserved(orderId,items);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "no use of this api")
    @PostMapping("/released/{orderId}")
    public ResponseEntity<Void> releaseReservation(@PathVariable @Positive Long orderId){
        inventoryService.release(orderId);
        return ResponseEntity.noContent().build();
    }
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Order Service call this Api internally after payment received successfully")
    @PostMapping("/confirm/{orderId}")
    public ResponseEntity<Void> confirmReservation(@PathVariable @Positive Long orderId){
        inventoryService.confirm(orderId);
        return ResponseEntity.noContent().build();
    }
    @Operation(summary = "Payment Service call this api internally")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/payment-started/{orderId}")
    public ResponseEntity<Void> paymentStarted(@PathVariable @Positive Long orderId){
        inventoryService.markPaymentStarted(orderId);
        return ResponseEntity.noContent().build();
    }
    @Operation(summary = "Order Service and Payment Service call this api internally when payment failed")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/payment-aborted/{orderId}")
    public ResponseEntity<Void> paymentAborted(@PathVariable @Positive Long orderId){
        inventoryService.clearPaymentStarted(orderId);
        return ResponseEntity.noContent().build();
    }
    //admin
    @Operation(summary = "Get all Stocks of inventory",description = "Required accessToken of admin")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/stocks")
    public ResponseEntity<Page<Inventory>> getAllStock(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Positive int size) {
        return ResponseEntity.ok(inventoryService.getAllStock(page, size));
    }
    //admin
    @Operation(summary = "Update Inventory items",description = "Required accessToken of admin")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Update inventory item successfully"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Something Records are not found"
            )
    })
    @SecurityRequirement(name = "bearerAuth")
    @PatchMapping("/update")
    public ResponseEntity<List<Inventory>> update(
            @NotEmpty @RequestBody List<@NotNull @Valid InventoryItem> inventoryItems){
        return new ResponseEntity<>(inventoryService.updateInventory(inventoryItems),HttpStatus.OK);
    }
    //admin
    @Operation(summary = "Search inventory by name", description = "Case-insensitive partial match with pagination; requires an admin access token")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/stock-name")
    public ResponseEntity<Page<Inventory>> getStock(
            @RequestParam @NotBlank String name,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Positive int size) {
        return new ResponseEntity<>(inventoryService.getStock(name, page, size), HttpStatus.OK);
    }
    //admin
    @Operation(summary = "Get Reserved Data from Reservation",description = "Required accessToken of admin")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/reserved")
    public ResponseEntity<Page<ReservationEntity>> getReservedRecords(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Positive int size) {
        return ResponseEntity.ok(inventoryService.getReservedRecords(page, size));
    }
    //admin
    @Operation(summary = "Get Released Data from Reservation",description = "Required accessToken of admin")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/released")
    public ResponseEntity<Page<ReservationEntity>> getReleasedRecords(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Positive int size) {
        return ResponseEntity.ok(inventoryService.getReleasedRecords(page, size));
    }
    //admin
    @Operation(summary = "Get Confirmed Data from Reservation",description = "Required accessToken of admin")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/confirmed")
    public ResponseEntity<Page<ReservationEntity>> getConfirmedRecords(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Positive int size) {
        return ResponseEntity.ok(inventoryService.getConfirmedRecords(page, size));
    }
    @DeleteMapping("/deleteCache")
    @Operation(summary = "Delete inventory data from cache",description = "Required accessToken of admin")
    public ResponseEntity<Void> deletecache(){
        inventoryService.deleteCache();
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }


}
