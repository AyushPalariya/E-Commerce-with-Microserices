package com.example.ProductService.Service;

import com.example.ProductService.Entities.Colors;
import com.example.ProductService.Entities.Gender;
import com.example.ProductService.Entities.Products;
import com.example.ProductService.Entities.Sizes;
import com.example.ProductService.ExceptionHandle.BadRequestException;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class ProductSpecification {

    public static Specification<Products> specification(String search, Double averageRating, String gender,
                                                        Boolean onSale, String color, String size,
                                                        Double minPrice, Double maxPrice) {
        if (averageRating != null && (!Double.isFinite(averageRating) || averageRating < 0))
            throw new BadRequestException("averageRating must be a non-negative number!");
        if (minPrice != null && (!Double.isFinite(minPrice) || minPrice < 0))
            throw new BadRequestException("minPrice must be a non-negative number!");
        if (maxPrice != null && (!Double.isFinite(maxPrice) || maxPrice < 0))
            throw new BadRequestException("maxPrice must be a non-negative number!");
        if (minPrice != null && maxPrice != null && minPrice > maxPrice)
            throw new BadRequestException("minPrice cannot be greater than maxPrice!");

        Gender genderFilter = null;
        if (gender != null && !gender.isBlank()) {
            try {
                genderFilter = Gender.valueOf(gender.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw new BadRequestException("gender must be MALE, FEMALE, UNISEX, BOYS, or GIRLS!");
            }
        }
        Gender requestedGender = genderFilter;

        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (search != null && !search.isBlank()) {
                String like = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                Predicate categoryMatch = criteriaBuilder.like(criteriaBuilder.lower(root.get("category")), like);
                Predicate nameMatch = criteriaBuilder.like(criteriaBuilder.lower(root.get("name")), like);
                Predicate descriptionMatch = criteriaBuilder.like(criteriaBuilder.lower(root.get("description")), like);
                predicates.add(criteriaBuilder.or(categoryMatch, nameMatch, descriptionMatch));
            }
            if (averageRating != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("avgRating"), averageRating));
            }
            if (requestedGender != null) {
                predicates.add(criteriaBuilder.equal(root.get("gender"), requestedGender));
            }
            if (onSale != null) {
                predicates.add(criteriaBuilder.equal(root.get("onSale"), onSale));
            }

            boolean needsColorJoin = color != null && !color.isBlank()
                    || size != null && !size.isBlank()
                    || minPrice != null || maxPrice != null;
            if (needsColorJoin) {
                Join<Products, Colors> colors = root.join("colors", JoinType.INNER);
                if (color != null && !color.isBlank()) {
                    predicates.add(criteriaBuilder.equal(
                            criteriaBuilder.lower(colors.get("color")), color.trim().toLowerCase(Locale.ROOT)));
                }
                if (size != null && !size.isBlank() || minPrice != null || maxPrice != null) {
                    Join<Colors, Sizes> sizes = colors.join("sizes", JoinType.INNER);
                    if (size != null && !size.isBlank()) {
                        predicates.add(criteriaBuilder.equal(
                                criteriaBuilder.lower(sizes.get("size")), size.trim().toLowerCase(Locale.ROOT)));
                    }
                    if (minPrice != null) {
                        predicates.add(criteriaBuilder.greaterThanOrEqualTo(sizes.<Double>get("amount"), minPrice));
                    }
                    if (maxPrice != null) {
                        predicates.add(criteriaBuilder.lessThanOrEqualTo(sizes.<Double>get("amount"), maxPrice));
                    }
                }
                // A product may match several colors or sizes; return it once and page products, not variants.
                query.distinct(true);
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }
}
