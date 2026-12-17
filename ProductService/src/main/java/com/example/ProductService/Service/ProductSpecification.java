package com.example.ProductService.Service;

import com.example.ProductService.Entities.Colors;
import com.example.ProductService.Entities.Gender;
import com.example.ProductService.Entities.Products;
import com.example.ProductService.Entities.Sizes;
import com.example.ProductService.ExceptionHandle.BadRequestException;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class ProductSpecification {
    private enum SortOption {
        ID_DESC, PRICE_ASC, PRICE_DESC, RATING_ASC, RATING_DESC, NAME_ASC, NAME_DESC, NEWEST, OLDEST
    }

    public static Specification<Products> specification(String search, Double averageRating, String gender,
                                                        Boolean onSale, String color, String size,
                                                        Double minPrice, Double maxPrice, String sortBy) {
        if (averageRating != null && (!Double.isFinite(averageRating) || averageRating < 0))
            throw new BadRequestException("averageRating must be a non-negative number!");
        if (minPrice != null && (!Double.isFinite(minPrice) || minPrice < 0))
            throw new BadRequestException("minPrice must be a non-negative number!");
        if (maxPrice != null && (!Double.isFinite(maxPrice) || maxPrice < 0))
            throw new BadRequestException("maxPrice must be a non-negative number!");
        if (minPrice != null && maxPrice != null && minPrice > maxPrice)
            throw new BadRequestException("minPrice cannot be greater than maxPrice!");

        Gender requestedGender = null;
        if (gender != null && !gender.isBlank()) {
            try {
                requestedGender = Gender.valueOf(gender.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw new BadRequestException("gender must be MALE, FEMALE, UNISEX, BOYS, or GIRLS!");
            }
        }
        SortOption sortOption = parseSortOption(sortBy);
        Gender genderFilter = requestedGender;

        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (search != null && !search.isBlank()) {
                String like = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                Predicate categoryMatch = criteriaBuilder.like(criteriaBuilder.lower(root.get("category")), like);
                Predicate nameMatch = criteriaBuilder.like(criteriaBuilder.lower(root.get("name")), like);
                Predicate descriptionMatch = criteriaBuilder.like(criteriaBuilder.lower(root.get("description")), like);
                predicates.add(criteriaBuilder.or(categoryMatch, nameMatch, descriptionMatch));
            }
            if (averageRating != null)
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.<Double>get("avgRating"), averageRating));
            if (genderFilter != null)
                predicates.add(criteriaBuilder.equal(root.get("gender"), genderFilter));
            if (onSale != null)
                predicates.add(criteriaBuilder.equal(root.get("onSale"), onSale));

            boolean needsVariantFilter = color != null && !color.isBlank()
                    || size != null && !size.isBlank() || minPrice != null || maxPrice != null;
            if (needsVariantFilter) {
                Subquery<Integer> matchingVariant = query.subquery(Integer.class);
                Root<Sizes> variantSize = matchingVariant.from(Sizes.class);
                Join<Sizes, Colors> variantColor = variantSize.join("colors");
                List<Predicate> variantPredicates = new ArrayList<>();
                variantPredicates.add(criteriaBuilder.equal(
                        variantColor.get("products").get("id"), root.get("id")));
                if (color != null && !color.isBlank())
                    variantPredicates.add(criteriaBuilder.equal(criteriaBuilder.lower(variantColor.get("color")),
                            color.trim().toLowerCase(Locale.ROOT)));
                if (size != null && !size.isBlank())
                    variantPredicates.add(criteriaBuilder.equal(criteriaBuilder.lower(variantSize.get("size")),
                            size.trim().toLowerCase(Locale.ROOT)));
                if (minPrice != null)
                    variantPredicates.add(criteriaBuilder.greaterThanOrEqualTo(variantSize.<Double>get("amount"), minPrice));
                if (maxPrice != null)
                    variantPredicates.add(criteriaBuilder.lessThanOrEqualTo(variantSize.<Double>get("amount"), maxPrice));
                matchingVariant.select(criteriaBuilder.literal(1))
                        .where(criteriaBuilder.and(variantPredicates.toArray(new Predicate[0])));
                predicates.add(criteriaBuilder.exists(matchingVariant));
            }

            // Pagination count queries should not carry ORDER BY clauses.
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                switch (sortOption) {
                    case ID_DESC -> query.orderBy(criteriaBuilder.desc(root.get("id")));
                    case PRICE_ASC, PRICE_DESC -> {
                        Subquery<Double> productPrice = query.subquery(Double.class);
                        Root<Sizes> priceSize = productPrice.from(Sizes.class);
                        productPrice.select(criteriaBuilder.min(priceSize.<Double>get("amount")))
                                .where(criteriaBuilder.equal(
                                        priceSize.get("colors").get("products").get("id"), root.get("id")));
                        query.orderBy(sortOption == SortOption.PRICE_ASC
                                        ? criteriaBuilder.asc(productPrice) : criteriaBuilder.desc(productPrice),
                                criteriaBuilder.desc(root.get("id")));
                    }
                    case RATING_ASC -> query.orderBy(criteriaBuilder.asc(root.get("avgRating")),
                            criteriaBuilder.desc(root.get("id")));
                    case RATING_DESC -> query.orderBy(criteriaBuilder.desc(root.get("avgRating")),
                            criteriaBuilder.desc(root.get("id")));
                    case NAME_ASC -> query.orderBy(criteriaBuilder.asc(criteriaBuilder.lower(root.get("name"))),
                            criteriaBuilder.desc(root.get("id")));
                    case NAME_DESC -> query.orderBy(criteriaBuilder.desc(criteriaBuilder.lower(root.get("name"))),
                            criteriaBuilder.desc(root.get("id")));
                    case NEWEST -> query.orderBy(criteriaBuilder.desc(root.get("created")),
                            criteriaBuilder.desc(root.get("id")));
                    case OLDEST -> query.orderBy(criteriaBuilder.asc(root.get("created")),
                            criteriaBuilder.desc(root.get("id")));
                }
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static SortOption parseSortOption(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) return SortOption.ID_DESC;
        return switch (sortBy.trim().toLowerCase(Locale.ROOT)) {
            case "price_asc", "amount_asc", "price", "amount" -> SortOption.PRICE_ASC;
            case "price_desc", "amount_desc" -> SortOption.PRICE_DESC;
            case "rating_asc" -> SortOption.RATING_ASC;
            case "rating_desc", "rating" -> SortOption.RATING_DESC;
            case "name_asc" -> SortOption.NAME_ASC;
            case "name_desc" -> SortOption.NAME_DESC;
            case "newest", "created_desc" -> SortOption.NEWEST;
            case "oldest", "created_asc" -> SortOption.OLDEST;
            default -> throw new BadRequestException(
                    "sortBy must be price_asc, price_desc, rating_asc, rating_desc, name_asc, name_desc, newest, or oldest!");
        };
    }
}
