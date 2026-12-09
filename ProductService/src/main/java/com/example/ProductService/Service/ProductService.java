package com.example.ProductService.Service;

import com.example.ProductService.Dto.ColorDto;
import com.example.ProductService.Dto.Product;
import com.example.ProductService.Dto.SizeDto;
import com.example.ProductService.Dto.VerifyProduct;
import com.example.ProductService.Entities.Colors;
import com.example.ProductService.Entities.Gender;
import com.example.ProductService.Entities.Products;
import com.example.ProductService.Entities.Sizes;
import com.example.ProductService.ExceptionHandle.BadRequestException;
import com.example.ProductService.ExceptionHandle.ConflictException;
import com.example.ProductService.ExceptionHandle.ProductIdsNotFound;
import com.example.ProductService.ExceptionHandle.ResourceNotFound;
import com.example.ProductService.Repository.InventoryFeign;
import com.example.ProductService.Repository.ProductRepo;
import feign.FeignException;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.util.UriUtils;


import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class ProductService {
    @Autowired
    private ProductRepo productRepo;
    @Autowired
    private InventoryFeign inventoryFeign;
    @Value("${PRODUCT_IMAGE_DIR:${products.images:uploads/products}}")
    private String folder;
    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "product", allEntries = true),
            @CacheEvict(value = "allProducts", allEntries = true),
            @CacheEvict(value = "newProducts",allEntries = true),
            @CacheEvict(value = "categoriesName",allEntries = true),
            @CacheEvict(value = "trending",allEntries = true),
            @CacheEvict(value = "categoryProducts",allEntries = true),
            @CacheEvict(value = "searchProducts",allEntries = true),
            @CacheEvict(value = "recentlyProducts",allEntries = true),
            @CacheEvict(value = "categoryGenderProducts",allEntries = true),
            @CacheEvict(value = "onSale",allEntries = true)
    })
    public List<Product> addProduct(List<Product> products) {
        if (products == null || products.isEmpty())
            throw new BadRequestException("At least one product is required!");
        List<Products> entities = new ArrayList<>(products.size());
        for (int productIndex = 0; productIndex < products.size(); productIndex++) {
            Product product = products.get(productIndex);
            if (product == null) throw new BadRequestException("Product at index " + productIndex + " is required!");
            String label = product.getName() == null ? "Product at index " + productIndex : "Product '" + product.getName() + "'";
            if (product.getName() == null || product.getName().isBlank()) throw new BadRequestException(label + ": name is required!");
            if (product.getCategory() == null || product.getCategory().isBlank()) throw new BadRequestException(label + ": category is required!");
            if (product.getDescription() == null || product.getDescription().isBlank()) throw new BadRequestException(label + ": description is required!");
            if (product.getColors() == null || product.getColors().isEmpty()) throw new BadRequestException(label + ": at least one color is required!");
            for (int colorIndex = 0; colorIndex < product.getColors().size(); colorIndex++) {
                ColorDto color = product.getColors().get(colorIndex);
                String colorLabel = label + ", color at index " + colorIndex;
                if (color == null) throw new BadRequestException(colorLabel + " is required!");
                if (color.getColor() == null || color.getColor().isBlank()) throw new BadRequestException(colorLabel + ": color name is required!");
                if (color.getColorOrderSequence() == null || color.getColorOrderSequence() <= 0) throw new BadRequestException(colorLabel + ": sequence must be positive!");
                if (color.getImages() == null || color.getImages().isBlank()) throw new BadRequestException(colorLabel + ": image URL is required!");
                if (color.getSizes() == null || color.getSizes().isEmpty()) throw new BadRequestException(colorLabel + ": at least one size is required!");
                for (SizeDto size : color.getSizes()) {
                    if (size == null || size.getSize() == null || size.getSize().isBlank() || size.getAmount() == null
                            || !Double.isFinite(size.getAmount()) || size.getAmount() <= 0)
                        throw new BadRequestException(colorLabel + ": every size needs a name and positive amount!");
                }
            }
            if (product.getGender() != null) product.setGender(asGender(product.getGender()).name());
            if (product.getDiscountPercentage() != null && (product.getDiscountPercentage() < 0 || product.getDiscountPercentage() > 100))
                throw new BadRequestException(label + ": discount percentage must be between 0 and 100!");
            if (product.getAvgRating() != null && (!Double.isFinite(product.getAvgRating()) || product.getAvgRating() < 0))
                throw new BadRequestException(label + ": average rating must be non-negative!");
            entities.add(toEntity(product));
        }
        return productRepo.saveAll(entities).stream().map(this::toDto).toList();
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "product", allEntries = true), @CacheEvict(value = "allProducts", allEntries = true),
            @CacheEvict(value = "newProducts", allEntries = true), @CacheEvict(value = "categoriesName", allEntries = true),
            @CacheEvict(value = "trending", allEntries = true), @CacheEvict(value = "categoryProducts", allEntries = true),
            @CacheEvict(value = "searchProducts", allEntries = true), @CacheEvict(value = "recentlyProducts", allEntries = true),
            @CacheEvict(value = "categoryGenderProducts", allEntries = true), @CacheEvict(value = "onSale", allEntries = true)
    })
    public List<Product> addProductsWithImages(List<Product> products, List<Integer> productIndexes,
                                                List<String> colorNames, List<MultipartFile> images) {
        if (products == null || products.isEmpty()) throw new BadRequestException("At least one product is required!");
        if (productIndexes == null || colorNames == null || images == null || images.isEmpty()
                || productIndexes.size() != images.size() || colorNames.size() != images.size())
            throw new BadRequestException("Provide a productIndex and colorName for every uploaded image!");
        List<ColorDto> matchedColors = new ArrayList<>();
        Set<String> targets = new HashSet<>();
        Set<Integer> productsWithImages = new HashSet<>();
        for (int i = 0; i < images.size(); i++) {
            Integer productIndex = productIndexes.get(i);
            String colorName = colorNames.get(i);
            if (productIndex == null || productIndex < 0 || productIndex >= products.size())
                throw new BadRequestException("Invalid productIndex for uploaded image at position " + i);
            if (colorName == null || colorName.isBlank()) throw new BadRequestException("colorName is required for every image!");
            Product product = products.get(productIndex);
            if (product == null || product.getColors() == null) throw new BadRequestException("Product/color details missing for image at position " + i);
            List<ColorDto> matches = product.getColors().stream().filter(c -> c != null && c.getColor() != null
                    && c.getColor().equalsIgnoreCase(colorName.trim())).toList();
            if (matches.size() != 1) throw new BadRequestException("colorName must match exactly one color on product index " + productIndex);
            if (!targets.add(productIndex + ":" + matches.get(0).getColor().toLowerCase(Locale.ROOT)))
                throw new BadRequestException("Only one image may be uploaded per product color!");
            productsWithImages.add(productIndex);
            matchedColors.add(matches.get(0));
        }
        if (productsWithImages.size() != products.size())
            throw new BadRequestException("Upload at least one image for every product in the batch!");
        List<String> storedUrls = new ArrayList<>();
        try {
            for (int i = 0; i < images.size(); i++) {
                String url = storeProductImage(products.get(productIndexes.get(i)).getName(), images.get(i));
                storedUrls.add(url);
                matchedColors.get(i).setImages(url);
            }
            return addProduct(products);
        } catch (RuntimeException ex) {
            deleteProductImages(storedUrls);
            throw ex;
        }
    }

    private String storeProductImage(String productName, MultipartFile image) {
        if (image == null || image.isEmpty()) throw new BadRequestException("Image file is required!");
        if (image.getSize() > 5 * 1024 * 1024) throw new BadRequestException("Image must be 5 MB or smaller!");
        String extension = switch (image.getContentType() == null ? "" : image.getContentType()) {
            case "image/jpeg" -> ".jpg"; case "image/png" -> ".png"; case "image/webp" -> ".webp";
            default -> throw new BadRequestException("Only JPG, PNG, or WEBP images are supported!");
        };
        String filename = UUID.randomUUID() + extension;
        String productDirectoryName = safeProductDirectoryName(productName);
        Path rootDirectory = Paths.get(folder).toAbsolutePath().normalize();
        Path directory = rootDirectory.resolve(productDirectoryName).normalize();
        if (!directory.startsWith(rootDirectory)) throw new BadRequestException("Invalid product name for image storage!");
        Path target = directory.resolve(filename);
        try (var input = image.getInputStream()) {
            Files.createDirectories(directory);
            Files.copy(input, target);
        } catch (IOException ex) {
            throw new BadRequestException("Could not save uploaded image!");
        }
        return "/products/images/" + UriUtils.encodePathSegment(productDirectoryName, java.nio.charset.StandardCharsets.UTF_8) + "/" + filename;
    }

    private String safeProductDirectoryName(String productName) {
        if (productName == null || productName.isBlank()) throw new BadRequestException("Product name is required for image storage!");
        String directoryName = productName.trim().replaceAll("[\\\\/:*?\"<>|]", "_");
        if (directoryName.isBlank() || directoryName.equals(".") || directoryName.equals(".."))
            throw new BadRequestException("Invalid product name for image storage!");
        return directoryName;
    }

    private void deleteProductImages(List<String> urls) {
        Path rootDirectory = Paths.get(folder).toAbsolutePath().normalize();
        for (String url : urls) {
            String relativePath = url.startsWith("/products/images/")
                    ? UriUtils.decode(url.substring("/products/images/".length()), java.nio.charset.StandardCharsets.UTF_8) : "";
            Path file = rootDirectory.resolve(relativePath).normalize();
            if (!file.startsWith(rootDirectory)) continue;
            try { Files.deleteIfExists(file); }
            catch (IOException ex) { log.warn("Could not remove image after product batch failure: {}", file, ex); }
        }
    }

    @Cacheable(value = "product",key="#id")
    @Transactional
    public Product getProduct(Long id){
        if (id == null || id <= 0) throw new BadRequestException("Product id must be positive!");
        Products p= productRepo.findById(id).orElseThrow(()->new ResourceNotFound("Product not found with id: "+id));
        return toDto(p);
    }
    @Caching(evict = {
            @CacheEvict(value = "product", allEntries = true),
            @CacheEvict(value = "allProducts", allEntries = true),
            @CacheEvict(value = "newProducts",allEntries = true),
            @CacheEvict(value = "categoriesName",allEntries = true),
            @CacheEvict(value = "trending",allEntries = true),
            @CacheEvict(value = "categoryProducts",allEntries = true),
            @CacheEvict(value = "searchProducts",allEntries = true),
            @CacheEvict(value = "recentlyProducts",allEntries = true),
            @CacheEvict(value = "categoryGenderProducts",allEntries = true),
            @CacheEvict(value = "onSale",allEntries = true)
    })
    @Transactional
    public Product updateProduct(Long id, Map<String,Object> mp){
        if (id == null || id <= 0) throw new BadRequestException("Product id must be positive!");
        if (mp == null || mp.isEmpty()) throw new BadRequestException("Product fields are required!");
        Products p= productRepo.findById(id).orElseThrow(()->new ResourceNotFound("Product not found with id: "+id));
        for (Map.Entry<String, Object> entry : mp.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            switch (key) {
                case "description" -> p.setDescription(asRequiredString(value, key));
                case "category" -> p.setCategory(asRequiredString(value, key));
                case "name" -> p.setName(asRequiredString(value, key));
                case "colors" -> replaceColors(p, value);
                case "colorImages" -> updateColorImages(p, value);
                case "gender" -> p.setGender(asGender(value));
                case "discountPercentage" -> {
                    Long discountPercentage = asLong(value, key);
                    p.setDiscountPercentage(discountPercentage);
                    p.setOnSale(discountPercentage != null && discountPercentage >= 10);
                }
                case "avgRating" -> p.setAvgRating(asDouble(value, key));
                default -> throw new BadRequestException("Unsupported product field: " + key);
            }
        }
        if (p.getCategory() == null || p.getCategory().isBlank()
                || p.getDescription() == null || p.getDescription().isBlank()
                || p.getName() == null || p.getName().isBlank())
            throw new BadRequestException("Category, description, and name are required!");

        if (p.getDiscountPercentage() != null
                && (p.getDiscountPercentage() < 0 || p.getDiscountPercentage() > 100))
            throw new BadRequestException("Discount percentage must be between 0 and 100!");
        if (p.getAvgRating() != null && (!Double.isFinite(p.getAvgRating()) || p.getAvgRating() < 0))
            throw new BadRequestException("Average rating must be a non-negative number!");
        p=productRepo.save(p);
        return toDto(p);
    }

    @Caching(evict = {
            @CacheEvict(value = "product", allEntries = true),
            @CacheEvict(value = "allProducts", allEntries = true),
            @CacheEvict(value = "newProducts",allEntries = true),
            @CacheEvict(value = "categoriesName",allEntries = true),
            @CacheEvict(value = "trending",allEntries = true),
            @CacheEvict(value = "categoryProducts",allEntries = true),
            @CacheEvict(value = "searchProducts",allEntries = true),
            @CacheEvict(value = "recentlyProducts",allEntries = true),
            @CacheEvict(value = "categoryGenderProducts",allEntries = true),
            @CacheEvict(value = "onSale",allEntries = true)
    })
    @Transactional
    public Map<String,String> deleteProduct(List<Long> ids){
        if (ids == null || ids.isEmpty()) {
            throw new BadRequestException("Product IDs cannot be empty!");
        }
        if (ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new BadRequestException("Product IDs must be positive!");
        }
        List<Long> uniqueIds = ids.stream()
                .distinct()
                .toList();
        for(Long id:uniqueIds){
            if(!productRepo.existsById(id)) throw new BadRequestException("Product with id "+id+" not found!");
        }
        try {
            inventoryFeign.deleteInventoryDataWithIds(uniqueIds).getBody();
            log.info("inventory data deleted");
        }
        catch (FeignException e){
            throw new BadRequestException("Unable to delete data from inventory service");
        }
        productRepo.deleteAllById(uniqueIds);
        System.out.println("product deleted!");
        return Map.of("SUCCESS","Product is successfully deleted.");
    }
    // Bump the key namespace so cached pages from before product-specific image URLs are not reused.
    @Cacheable(value = "allProducts", key = "'v2-' + #page + '-' + T(java.lang.Math).min(#size, 20)")
    @Transactional
    public Page<Product> getAllProduct(int page,int size){
        if (page < 0 || size <= 0) {
            throw new BadRequestException("Invalid pagination parameters!");
        }
        size=Math.min(size,20);
        Pageable pageable=PageRequest.of(page,size, Sort.by("id").descending());
        Page<Products> result=productRepo.findAll(pageable);
        if(result.isEmpty()||result.getTotalPages()<=page) throw new BadRequestException("Page does not exist");
        return result.map(this::toDto);
    }

    @Caching(evict = {
            @CacheEvict(value = "product", allEntries = true),
            @CacheEvict(value = "allProducts", allEntries = true),
            @CacheEvict(value = "newProducts",allEntries = true),
            @CacheEvict(value = "categoriesName",allEntries = true),
            @CacheEvict(value = "trending",allEntries = true),
            @CacheEvict(value = "categoryProducts",allEntries = true),
            @CacheEvict(value = "searchProducts",allEntries = true),
            @CacheEvict(value = "recentlyProducts",allEntries = true),
            @CacheEvict(value = "categoryGenderProducts",allEntries = true),
            @CacheEvict(value = "onSale",allEntries = true)
    })
    public void clearProductCache() {
        System.out.println("Product cache cleared!");
    }

    @Transactional
    public List<Product> getAllProductsById(List<Long> ids) {
        List<Products> allById = productRepo.findAllById(ids);
        return allById.stream().map(this::toDto).toList();
    }
    @Transactional
    public List<VerifyProduct> verify(List<VerifyProduct> products) {
        if (products == null || products.isEmpty()) throw new BadRequestException("At least one product is required!");
        if (products.stream().anyMatch(product -> product == null || product.getId() == null || product.getId() <= 0
                || product.getName() == null || product.getName().isBlank()))
            throw new BadRequestException("Each product must have a valid id and name!");
        List<Long> ids=products.stream().map(VerifyProduct::getId).toList();
        List<VerifyProduct> verify=productRepo.findVerifyProducts(ids);
        Map<Long,String> mp=verify.stream().collect(Collectors.toMap(VerifyProduct::getId,VerifyProduct::getName));
        for(VerifyProduct p:products){
            if(!p.getName().equalsIgnoreCase(mp.get(p.getId()))){
                throw new ProductIdsNotFound("Invalid product ID or name: "+p.getId()+"-"+p.getName());
            }
        }
        return verify;
    }
    @Transactional
    @Cacheable(
            value = "searchProducts",
            key = "(#keyword == null ? '' : #keyword.trim().toLowerCase()) + '-' + #page + '-' + T(java.lang.Math).min(#size, 20)"
    )
    public Page<Product> search(String keyword, int page, int size){
        if(keyword==null||keyword.isBlank()) throw new BadRequestException("Please search something!");
        if (page < 0 || size <= 0) {
            throw new BadRequestException("Invalid pagination parameters!");
        }
        keyword = keyword.trim();
        size=Math.min(size,20);
        Pageable pageable = PageRequest.of(page, size);
        Page<Products> result = productRepo.searchByKeywordOrderByLowestVariantPrice(keyword, pageable);
        return result.map(this::toDto);
    }

    private Product toDto(Products p) {
        Product product = new Product();
        product.setId(p.getId());
        product.setCategory(p.getCategory());
        product.setDescription(p.getDescription());
        product.setName(p.getName());
        product.setAvgRating(p.getAvgRating());
        product.setGender(String.valueOf(p.getGender()));
        product.setDiscountPercentage(p.getDiscountPercentage());
        product.setOnSale(p.getOnSale());

        List<ColorDto> colors = p.getColors() == null
                ? new ArrayList<>()
                : p.getColors().stream().map(color -> {
                    ColorDto colorDto = new ColorDto();
                    colorDto.setColorId(color.getId());
                    colorDto.setColor(color.getColor());
                    colorDto.setColorOrderSequence(color.getColorOrderSequence());
                    colorDto.setImages(color.getImages());

                    List<SizeDto> sizes = color.getSizes() == null
                            ? new ArrayList<>()
                            : color.getSizes().stream().map(size -> {
                                SizeDto sizeDto = new SizeDto();
                                sizeDto.setSizeId(size.getId());
                                sizeDto.setSize(size.getSize());
                                sizeDto.setAmount(size.getAmount());
                                return sizeDto;
                            }).toList();
                    colorDto.setSizes(sizes);
                    return colorDto;
                }).toList();
        product.setColors(colors);

        return product;
    }

    private Products toEntity(Product product) {
        Products entity = new Products();
        entity.setCategory(product.getCategory());
        entity.setDescription(product.getDescription());
        entity.setName(product.getName());
        entity.setAvgRating(product.getAvgRating());
        entity.setGender(Gender.valueOf(product.getGender()));
        Long disPer=product.getDiscountPercentage();
        entity.setDiscountPercentage(disPer);
        entity.setOnSale(disPer >= 10);
        List<Colors> colors = new ArrayList<>();
        for(ColorDto cd:product.getColors()){
            Colors cc=new Colors();
            cc.setColorOrderSequence(cd.getColorOrderSequence());
            cc.setImages(cd.getImages());
            cc.setColor(cd.getColor());
            List<Sizes> sizes=new ArrayList<>();
            for(SizeDto sd:cd.getSizes()){
                 Sizes ss=new Sizes();
                 ss.setAmount(sd.getAmount());
                 ss.setSize(sd.getSize());
                 ss.setColors(cc);
                 sizes.add(ss);
            }
            cc.setProducts(entity);
            cc.setSizes(sizes);
            colors.add(cc);
        }
        entity.setColors(colors);
        return entity;
    }



    private String asRequiredString(Object value, String field) {
        if (!(value instanceof String text) || text.isBlank())
            throw new BadRequestException(field + " must be a non-blank string!");
        return text;
    }

    private List<Colors> asColors(Object value, Products product) {
        if (!(value instanceof List<?> values))
            throw new BadRequestException("colors must be a list!");

        List<Colors> colors = new ArrayList<>();
        for (Object item : values) {
            if (!(item instanceof Map<?, ?> colorData))
                throw new BadRequestException("Each color must be an object!");

            Colors color = new Colors();
            color.setColor(asRequiredString(colorData.get("color"), "color"));
            color.setImages(asRequiredString(colorData.get("images"), "images"));
            Long sequence = asLong(colorData.get("colorOrderSequence"), "colorOrderSequence");
            if (sequence == null || sequence <= 0)
                throw new BadRequestException("colorOrderSequence must be positive!");
            color.setColorOrderSequence(sequence);
            color.setProducts(product);

            Object sizesValue = colorData.get("sizes");
            if (!(sizesValue instanceof List<?> sizeValues) || sizeValues.isEmpty())
                throw new BadRequestException("Each color must have at least one size!");
            List<Sizes> sizes = new ArrayList<>();
            for (Object sizeItem : sizeValues) {
                if (!(sizeItem instanceof Map<?, ?> sizeData))
                    throw new BadRequestException("Each size must be an object!");
                Sizes size = new Sizes();
                size.setSize(asRequiredString(sizeData.get("size"), "size"));
                Double amount = asDouble(sizeData.get("amount"), "amount");
                if (amount == null || !Double.isFinite(amount) || amount <= 0)
                    throw new BadRequestException("Size amount must be a positive number!");
                size.setAmount(amount);
                size.setColors(color);
                sizes.add(size);
            }
            color.setSizes(sizes);
            colors.add(color);
        }
        return colors;
    }

    private void replaceColors(Products product, Object value) {
        List<Colors> colors = asColors(value, product);
        if (product.getColors() == null) {
            product.setColors(colors);
        } else {
            product.getColors().clear();
            product.getColors().addAll(colors);
        }
    }

    private void updateColorImages(Products product, Object value) {
        if (!(value instanceof List<?> updates) || updates.isEmpty())
            throw new BadRequestException("colorImages must be a non-empty list!");

        Map<Long, Colors> colorsById = new HashMap<>();
        if (product.getColors() != null) {
            for (Colors color : product.getColors()) {
                if (color.getId() != null) colorsById.put(color.getId(), color);
            }
        }

        Set<Long> updatedColorIds = new HashSet<>();
        for (Object item : updates) {
            if (!(item instanceof Map<?, ?> imageData))
                throw new BadRequestException("Each color image update must be an object!");

            Object rawColorId = imageData.get("colorId");
            Long colorId = asLong(rawColorId, "colorId");
            if (colorId == null || colorId <= 0
                    || !(rawColorId instanceof Number number)
                    || !Double.isFinite(number.doubleValue())
                    || number.doubleValue() != colorId)
                throw new BadRequestException("colorId must be a positive whole number!");
            if (!updatedColorIds.add(colorId))
                throw new BadRequestException("Each color can only be updated once per request!");

            Colors color = colorsById.get(colorId);
            if (color == null)
                throw new BadRequestException("Color " + colorId + " does not belong to product " + product.getId() + "!");
            color.setImages(asRequiredString(imageData.get("images"), "images"));
        }
    }

    private Double asDouble(Object value, String field) {
        if (value == null) return null;
        if (!(value instanceof Number number)) throw new BadRequestException(field + " must be numeric!");
        return number.doubleValue();
    }

    private Long asLong(Object value, String field) {
        if (value == null) return null;
        if (!(value instanceof Number number)) throw new BadRequestException(field + " must be numeric!");
        return number.longValue();
    }

    private Gender asGender(Object value) {
        if (value == null) return null;
        if (value instanceof Gender gender) return gender;
        if (!(value instanceof String gender))
            throw new BadRequestException("gender must be MALE, FEMALE, UNISEX, BOYS, or GIRLS!");
        try {
            return Gender.valueOf(gender.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("gender must be MALE, FEMALE, UNISEX, BOYS, or GIRLS!");
        }
    }
    @Caching(evict = {
            @CacheEvict(value = "product", allEntries = true),
            @CacheEvict(value = "allProducts", allEntries = true),
            @CacheEvict(value = "newProducts",allEntries = true),
            @CacheEvict(value = "categoriesName",allEntries = true),
            @CacheEvict(value = "trending",allEntries = true),
            @CacheEvict(value = "categoryProducts",allEntries = true),
            @CacheEvict(value = "searchProducts",allEntries = true),
            @CacheEvict(value = "recentlyProducts",allEntries = true),
            @CacheEvict(value = "categoryGenderProducts",allEntries = true),
            @CacheEvict(value = "onSale",allEntries = true)
    })
    @Transactional
    public void deleteAll() {
        try {
            inventoryFeign.deleteAllInventoryData().getBody();
            log.info("Inventory data deleted successfully");
        } catch (FeignException ex) {
            log.error("Failed to delete inventory data: {}", ex.getMessage());
            throw new BadRequestException(
                    "Unable to delete inventory data. Products were not deleted."
            );
        }
        productRepo.deleteAll();
        log.info("deleteAll Products");
    }
    @Transactional
    @Caching(evict = {
            @CacheEvict(value = "product", allEntries = true),
            @CacheEvict(value = "allProducts", allEntries = true),
            @CacheEvict(value = "newProducts", allEntries = true),
            @CacheEvict(value = "categoriesName", allEntries = true),
            @CacheEvict(value = "trending", allEntries = true),
            @CacheEvict(value = "categoryProducts", allEntries = true),
            @CacheEvict(value = "searchProducts", allEntries = true),
            @CacheEvict(value = "recentlyProducts", allEntries = true),
            @CacheEvict(value = "categoryGenderProducts", allEntries = true),
            @CacheEvict(value = "onSale", allEntries = true)
    })
    public Map<String, String> updateImage(Long productId, Long colorId, String colorName,
                                           String newColorName, MultipartFile file) {
        if (productId == null || productId <= 0) throw new BadRequestException("ProductId must be positive!");
        if (colorId == null || colorId <= 0) throw new BadRequestException("ColorId must be positive!");
        if (colorName == null || colorName.isBlank()) throw new BadRequestException("Color name is required!");
        if (file == null || file.isEmpty()) throw new BadRequestException("Image file is required!");
        if (file.getSize() > 5 * 1024 * 1024) throw new BadRequestException("Image must be 5 MB or smaller!");

        String extension = switch (file.getContentType() == null ? "" : file.getContentType()) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> throw new BadRequestException("Only JPG, PNG, or WEBP images are supported!");
        };

        Products product = productRepo.findById(productId)
                .orElseThrow(() -> new ResourceNotFound("Product not found with id: " + productId));
        Colors color = product.getColors() == null ? null : product.getColors().stream()
                .filter(candidate -> colorId.equals(candidate.getId()))
                .findFirst()
                .orElse(null);
        if (color == null) throw new BadRequestException("Color not found for product: " + productId);
        if (color.getColor() == null || !color.getColor().equalsIgnoreCase(colorName.trim()))
            throw new BadRequestException("Color name does not match colorId " + colorId + "!");
        if (newColorName != null) {
            String normalizedNewColorName = newColorName.trim();
            if (normalizedNewColorName.isEmpty()) throw new BadRequestException("New color name is required!");
            boolean nameAlreadyUsed = product.getColors().stream()
                    .filter(candidate -> !colorId.equals(candidate.getId()))
                    .anyMatch(candidate -> candidate.getColor() != null
                            && candidate.getColor().trim().equalsIgnoreCase(normalizedNewColorName));
            if (nameAlreadyUsed) throw new BadRequestException("Color name already exists for this product!");
        }

        String filename = UUID.randomUUID() + extension;
        String productDirectoryName = safeProductDirectoryName(product.getName());
        Path rootDirectory = Paths.get(folder).toAbsolutePath().normalize();
        Path imageDirectory = rootDirectory.resolve(productDirectoryName).normalize();
        if (!imageDirectory.startsWith(rootDirectory)) throw new BadRequestException("Invalid product name for image storage!");
        try (var input = file.getInputStream()) {
            Files.createDirectories(imageDirectory);
            Files.copy(input, imageDirectory.resolve(filename));
        } catch (IOException exception) {
            throw new BadRequestException("Could not save image file!");
        }

        String imageUrl = "/products/images/" + UriUtils.encodePathSegment(productDirectoryName, java.nio.charset.StandardCharsets.UTF_8) + "/" + filename;
        color.setImages(imageUrl);
        if (newColorName != null) color.setColor(newColorName.trim());
        productRepo.save(product);
        return Map.of("productId", String.valueOf(productId),
                "colorId", String.valueOf(colorId), "colorName", color.getColor(), "imageUrl", imageUrl);
    }
}
