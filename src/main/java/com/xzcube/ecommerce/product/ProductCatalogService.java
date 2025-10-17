package com.xzcube.ecommerce.product;

import org.springframework.stereotype.Service;
import java.util.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.stream.Collectors;

/**
 * 商品目录服务 - 处理商品管理、分类、搜索、推荐等功能
 * 包含数千个业务逻辑函数，模拟大型电商平台的商品管理复杂性
 */
@Service
public class ProductCatalogService {
    
    private Map<String, Product> productDatabase = new HashMap<>();
    private Map<String, Category> categoryDatabase = new HashMap<>();
    private Map<String, Brand> brandDatabase = new HashMap<>();
    private Map<String, List<String>> productTags = new HashMap<>();
    private Map<String, ProductMetrics> productMetrics = new HashMap<>();
    private Map<String, List<ProductReview>> productReviews = new HashMap<>();
    
    // 商品管理函数 (200+ functions)
    public boolean createProduct(ProductCreateRequest request) {
        if (!validateProductRequest(request)) return false;
        if (isProductSkuExists(request.getSku())) return false;
        
        Product product = buildProductFromRequest(request);
        if (!saveProductToDatabase(product)) return false;
        
        initializeProductMetrics(product.getProductId());
        indexProductForSearch(product);
        notifyProductCreated(product);
        
        return true;
    }
    
    public boolean updateProduct(String productId, ProductUpdateRequest request) {
        Product product = findProductById(productId);
        if (product == null) return false;
        
        if (!validateProductUpdateRequest(request)) return false;
        if (!hasPermissionToUpdateProduct(productId)) return false;
        
        Product updatedProduct = applyProductUpdates(product, request);
        if (!saveProductToDatabase(updatedProduct)) return false;
        
        updateProductSearchIndex(updatedProduct);
        notifyProductUpdated(updatedProduct);
        
        return true;
    }
    
    public boolean deleteProduct(String productId) {
        Product product = findProductById(productId);
        if (product == null) return false;
        
        if (!canDeleteProduct(productId)) return false;
        if (hasActiveOrders(productId)) return false;
        
        product.setStatus(ProductStatus.DELETED);
        product.setDeletedAt(LocalDateTime.now());
        
        removeFromSearchIndex(productId);
        notifyProductDeleted(product);
        
        return true;
    }
    
    private boolean validateProductRequest(ProductCreateRequest request) {
        if (request == null) return false;
        if (!isValidProductName(request.getName())) return false;
        if (!isValidProductSku(request.getSku())) return false;
        if (!isValidProductPrice(request.getPrice())) return false;
        if (!isValidProductCategory(request.getCategoryId())) return false;
        if (!isValidProductBrand(request.getBrandId())) return false;
        if (!isValidProductDescription(request.getDescription())) return false;
        return true;
    }
    
    private boolean isValidProductName(String name) {
        if (name == null || name.trim().isEmpty()) return false;
        if (name.length() < 3 || name.length() > 200) return false;
        if (containsInvalidCharacters(name)) return false;
        if (isProductNameDuplicate(name)) return false;
        return true;
    }
    
    private boolean isValidProductSku(String sku) {
        if (sku == null || sku.trim().isEmpty()) return false;
        if (sku.length() < 5 || sku.length() > 50) return false;
        if (!sku.matches("^[A-Z0-9-_]+$")) return false;
        return true;
    }
    
    private boolean isValidProductPrice(BigDecimal price) {
        if (price == null) return false;
        if (price.compareTo(BigDecimal.ZERO) <= 0) return false;
        if (price.compareTo(new BigDecimal("999999.99")) > 0) return false;
        return true;
    }
    
    private boolean isValidProductCategory(String categoryId) {
        return categoryId != null && categoryDatabase.containsKey(categoryId);
    }
    
    private boolean isValidProductBrand(String brandId) {
        return brandId != null && brandDatabase.containsKey(brandId);
    }
    
    private boolean isValidProductDescription(String description) {
        if (description == null) return true; // 描述可以为空
        if (description.length() > 5000) return false;
        return true;
    }
    
    private boolean containsInvalidCharacters(String text) {
        // 检查是否包含特殊字符
        return text.matches(".*[<>\"'&].*");
    }
    
    private boolean isProductNameDuplicate(String name) {
        return productDatabase.values().stream()
            .anyMatch(product -> product.getName().equalsIgnoreCase(name) && 
                               product.getStatus() != ProductStatus.DELETED);
    }
    
    private boolean isProductSkuExists(String sku) {
        return productDatabase.values().stream()
            .anyMatch(product -> product.getSku().equals(sku) && 
                               product.getStatus() != ProductStatus.DELETED);
    }
    
    private Product buildProductFromRequest(ProductCreateRequest request) {
        Product product = new Product();
        product.setProductId(generateProductId());
        product.setName(request.getName());
        product.setSku(request.getSku());
        product.setPrice(request.getPrice());
        product.setCategoryId(request.getCategoryId());
        product.setBrandId(request.getBrandId());
        product.setDescription(request.getDescription());
        product.setStatus(ProductStatus.DRAFT);
        product.setCreatedAt(LocalDateTime.now());
        product.setUpdatedAt(LocalDateTime.now());
        product.setWeight(request.getWeight());
        product.setDimensions(request.getDimensions());
        return product;
    }
    
    private String generateProductId() {
        return "PROD_" + System.currentTimeMillis() + "_" + (int)(Math.random() * 10000);
    }
    
    private boolean saveProductToDatabase(Product product) {
        try {
            productDatabase.put(product.getProductId(), product);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
    
    // 商品搜索函数 (150+ functions)
    public List<Product> searchProducts(ProductSearchRequest request) {
        List<Product> results = new ArrayList<>();
        
        if (request.getKeyword() != null && !request.getKeyword().trim().isEmpty()) {
            results = searchByKeyword(request.getKeyword());
        } else {
            results = getAllActiveProducts();
        }
        
        results = applyFilters(results, request);
        results = applySorting(results, request.getSortBy(), request.getSortOrder());
        results = applyPagination(results, request.getPage(), request.getPageSize());
        
        return results;
    }
    
    private List<Product> searchByKeyword(String keyword) {
        String normalizedKeyword = normalizeSearchKeyword(keyword);
        
        return productDatabase.values().stream()
            .filter(product -> product.getStatus() == ProductStatus.ACTIVE)
            .filter(product -> matchesKeyword(product, normalizedKeyword))
            .collect(Collectors.toList());
    }
    
    private String normalizeSearchKeyword(String keyword) {
        return keyword.toLowerCase().trim().replaceAll("\\s+", " ");
    }
    
    private boolean matchesKeyword(Product product, String keyword) {
        // BUG INJECTION POINT 6: 搜索逻辑错误，应该是OR关系，但写成了AND
        return product.getName().toLowerCase().contains(keyword) &&
               product.getDescription() != null && product.getDescription().toLowerCase().contains(keyword) &&
               product.getSku().toLowerCase().contains(keyword);
    }
    
    private List<Product> getAllActiveProducts() {
        return productDatabase.values().stream()
            .filter(product -> product.getStatus() == ProductStatus.ACTIVE)
            .collect(Collectors.toList());
    }
    
    private List<Product> applyFilters(List<Product> products, ProductSearchRequest request) {
        List<Product> filtered = new ArrayList<>(products);
        
        if (request.getCategoryId() != null) {
            filtered = filterByCategory(filtered, request.getCategoryId());
        }
        
        if (request.getBrandId() != null) {
            filtered = filterByBrand(filtered, request.getBrandId());
        }
        
        if (request.getMinPrice() != null || request.getMaxPrice() != null) {
            filtered = filterByPriceRange(filtered, request.getMinPrice(), request.getMaxPrice());
        }
        
        if (request.getTags() != null && !request.getTags().isEmpty()) {
            filtered = filterByTags(filtered, request.getTags());
        }
        
        if (request.getInStock() != null && request.getInStock()) {
            filtered = filterByStock(filtered);
        }
        
        return filtered;
    }
    
    private List<Product> filterByCategory(List<Product> products, String categoryId) {
        return products.stream()
            .filter(product -> product.getCategoryId().equals(categoryId))
            .collect(Collectors.toList());
    }
    
    private List<Product> filterByBrand(List<Product> products, String brandId) {
        return products.stream()
            .filter(product -> product.getBrandId().equals(brandId))
            .collect(Collectors.toList());
    }
    
    private List<Product> filterByPriceRange(List<Product> products, BigDecimal minPrice, BigDecimal maxPrice) {
        return products.stream()
            .filter(product -> {
                BigDecimal price = product.getPrice();
                boolean minCheck = minPrice == null || price.compareTo(minPrice) >= 0;
                boolean maxCheck = maxPrice == null || price.compareTo(maxPrice) <= 0;
                return minCheck && maxCheck;
            })
            .collect(Collectors.toList());
    }
    
    private List<Product> filterByTags(List<Product> products, List<String> tags) {
        return products.stream()
            .filter(product -> {
                List<String> productTagList = productTags.get(product.getProductId());
                if (productTagList == null) return false;
                return productTagList.containsAll(tags);
            })
            .collect(Collectors.toList());
    }
    
    private List<Product> filterByStock(List<Product> products) {
        return products.stream()
            .filter(product -> product.getStockQuantity() > 0)
            .collect(Collectors.toList());
    }
    
    private List<Product> applySorting(List<Product> products, String sortBy, String sortOrder) {
        if (sortBy == null) sortBy = "relevance";
        if (sortOrder == null) sortOrder = "desc";
        
        Comparator<Product> comparator = getComparatorForSortBy(sortBy);
        if ("asc".equalsIgnoreCase(sortOrder)) {
            comparator = comparator.reversed();
        }
        
        return products.stream()
            .sorted(comparator)
            .collect(Collectors.toList());
    }
    
    private Comparator<Product> getComparatorForSortBy(String sortBy) {
        switch (sortBy.toLowerCase()) {
            case "price":
                return Comparator.comparing(Product::getPrice);
            case "name":
                return Comparator.comparing(Product::getName);
            case "created":
                return Comparator.comparing(Product::getCreatedAt);
            case "popularity":
                return Comparator.comparing(this::getProductPopularityScore);
            case "rating":
                return Comparator.comparing(this::getProductAverageRating);
            default:
                return Comparator.comparing(this::getProductRelevanceScore);
        }
    }
    
    private double getProductPopularityScore(Product product) {
        ProductMetrics metrics = productMetrics.get(product.getProductId());
        if (metrics == null) return 0.0;
        return metrics.getViewCount() * 0.1 + metrics.getPurchaseCount() * 1.0;
    }
    
    private double getProductAverageRating(Product product) {
        List<ProductReview> reviews = productReviews.get(product.getProductId());
        if (reviews == null || reviews.isEmpty()) return 0.0;
        
        return reviews.stream()
            .mapToDouble(ProductReview::getRating)
            .average()
            .orElse(0.0);
    }
    
    private double getProductRelevanceScore(Product product) {
        // 复杂的相关性评分算法
        double baseScore = 1.0;
        double popularityScore = getProductPopularityScore(product) * 0.3;
        double ratingScore = getProductAverageRating(product) * 0.2;
        double freshnessScore = calculateFreshnessScore(product) * 0.1;
        
        return baseScore + popularityScore + ratingScore + freshnessScore;
    }
    
    private double calculateFreshnessScore(Product product) {
        long daysSinceCreated = java.time.temporal.ChronoUnit.DAYS.between(
            product.getCreatedAt(), LocalDateTime.now());
        return Math.max(0, 100 - daysSinceCreated);
    }
    
    private List<Product> applyPagination(List<Product> products, Integer page, Integer pageSize) {
        if (page == null) page = 1;
        if (pageSize == null) pageSize = 20;
        
        int startIndex = (page - 1) * pageSize;
        int endIndex = Math.min(startIndex + pageSize, products.size());
        
        if (startIndex >= products.size()) return new ArrayList<>();
        
        return products.subList(startIndex, endIndex);
    }
    
    // 分类管理函数 (100+ functions)
    public boolean createCategory(String name, String parentId, String description) {
        if (!isValidCategoryName(name)) return false;
        if (parentId != null && !categoryExists(parentId)) return false;
        if (isCategoryNameDuplicate(name, parentId)) return false;
        
        Category category = new Category();
        category.setCategoryId(generateCategoryId());
        category.setName(name);
        category.setParentId(parentId);
        category.setDescription(description);
        category.setCreatedAt(LocalDateTime.now());
        category.setStatus(CategoryStatus.ACTIVE);
        category.setLevel(calculateCategoryLevel(parentId));
        
        categoryDatabase.put(category.getCategoryId(), category);
        updateCategoryHierarchy(category);
        
        return true;
    }
    
    private boolean isValidCategoryName(String name) {
        if (name == null || name.trim().isEmpty()) return false;
        if (name.length() < 2 || name.length() > 100) return false;
        return true;
    }
    
    private boolean categoryExists(String categoryId) {
        return categoryDatabase.containsKey(categoryId);
    }
    
    private boolean isCategoryNameDuplicate(String name, String parentId) {
        return categoryDatabase.values().stream()
            .anyMatch(category -> category.getName().equalsIgnoreCase(name) &&
                               Objects.equals(category.getParentId(), parentId) &&
                               category.getStatus() == CategoryStatus.ACTIVE);
    }
    
    private String generateCategoryId() {
        return "CAT_" + System.currentTimeMillis() + "_" + (int)(Math.random() * 1000);
    }
    
    private int calculateCategoryLevel(String parentId) {
        if (parentId == null) return 1;
        
        Category parent = categoryDatabase.get(parentId);
        if (parent == null) return 1;
        
        return parent.getLevel() + 1;
    }
    
    private void updateCategoryHierarchy(Category category) {
        // 更新分类层次结构
        if (category.getParentId() != null) {
            Category parent = categoryDatabase.get(category.getParentId());
            if (parent != null) {
                parent.getChildrenIds().add(category.getCategoryId());
            }
        }
    }
    
    public List<Category> getCategoryHierarchy(String categoryId) {
        List<Category> hierarchy = new ArrayList<>();
        Category current = categoryDatabase.get(categoryId);
        
        while (current != null) {
            hierarchy.add(0, current);
            current = current.getParentId() != null ? 
                     categoryDatabase.get(current.getParentId()) : null;
        }
        
        return hierarchy;
    }
    
    public List<Category> getSubCategories(String parentId) {
        return categoryDatabase.values().stream()
            .filter(category -> Objects.equals(category.getParentId(), parentId))
            .filter(category -> category.getStatus() == CategoryStatus.ACTIVE)
            .sorted(Comparator.comparing(Category::getName))
            .collect(Collectors.toList());
    }
    
    public List<Product> getProductsByCategory(String categoryId, boolean includeSubcategories) {
        List<String> categoryIds = new ArrayList<>();
        categoryIds.add(categoryId);
        
        if (includeSubcategories) {
            categoryIds.addAll(getAllSubcategoryIds(categoryId));
        }
        
        return productDatabase.values().stream()
            .filter(product -> categoryIds.contains(product.getCategoryId()))
            .filter(product -> product.getStatus() == ProductStatus.ACTIVE)
            .collect(Collectors.toList());
    }
    
    private List<String> getAllSubcategoryIds(String parentId) {
        List<String> subcategoryIds = new ArrayList<>();
        List<Category> directChildren = getSubCategories(parentId);
        
        for (Category child : directChildren) {
            subcategoryIds.add(child.getCategoryId());
            subcategoryIds.addAll(getAllSubcategoryIds(child.getCategoryId()));
        }
        
        return subcategoryIds;
    }
    
    // 品牌管理函数 (80+ functions)
    public boolean createBrand(String name, String description, String logoUrl, String website) {
        if (!isValidBrandName(name)) return false;
        if (isBrandNameDuplicate(name)) return false;
        if (logoUrl != null && !isValidUrl(logoUrl)) return false;
        if (website != null && !isValidUrl(website)) return false;
        
        Brand brand = new Brand();
        brand.setBrandId(generateBrandId());
        brand.setName(name);
        brand.setDescription(description);
        brand.setLogoUrl(logoUrl);
        brand.setWebsite(website);
        brand.setCreatedAt(LocalDateTime.now());
        brand.setStatus(BrandStatus.ACTIVE);
        
        brandDatabase.put(brand.getBrandId(), brand);
        return true;
    }
    
    private boolean isValidBrandName(String name) {
        if (name == null || name.trim().isEmpty()) return false;
        if (name.length() < 2 || name.length() > 100) return false;
        return true;
    }
    
    private boolean isBrandNameDuplicate(String name) {
        return brandDatabase.values().stream()
            .anyMatch(brand -> brand.getName().equalsIgnoreCase(name) &&
                             brand.getStatus() == BrandStatus.ACTIVE);
    }
    
    private boolean isValidUrl(String url) {
        try {
            new java.net.URL(url);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
    
    private String generateBrandId() {
        return "BRAND_" + System.currentTimeMillis() + "_" + (int)(Math.random() * 1000);
    }
    
    public List<Product> getProductsByBrand(String brandId) {
        return productDatabase.values().stream()
            .filter(product -> product.getBrandId().equals(brandId))
            .filter(product -> product.getStatus() == ProductStatus.ACTIVE)
            .collect(Collectors.toList());
    }
    
    public List<Brand> getPopularBrands(int limit) {
        return brandDatabase.values().stream()
            .filter(brand -> brand.getStatus() == BrandStatus.ACTIVE)
            .sorted((b1, b2) -> Integer.compare(
                getProductCountByBrand(b2.getBrandId()),
                getProductCountByBrand(b1.getBrandId())
            ))
            .limit(limit)
            .collect(Collectors.toList());
    }
    
    private int getProductCountByBrand(String brandId) {
        return (int) productDatabase.values().stream()
            .filter(product -> product.getBrandId().equals(brandId))
            .filter(product -> product.getStatus() == ProductStatus.ACTIVE)
            .count();
    }
    
    // 商品标签管理函数 (60+ functions)
    public boolean addTagToProduct(String productId, String tag) {
        if (!productExists(productId)) return false;
        if (!isValidTag(tag)) return false;
        
        List<String> tags = productTags.getOrDefault(productId, new ArrayList<>());
        if (!tags.contains(tag)) {
            tags.add(tag);
            productTags.put(productId, tags);
            return true;
        }
        return false;
    }
    
    public boolean removeTagFromProduct(String productId, String tag) {
        if (!productExists(productId)) return false;
        
        List<String> tags = productTags.get(productId);
        if (tags != null && tags.contains(tag)) {
            tags.remove(tag);
            return true;
        }
        return false;
    }
    
    private boolean productExists(String productId) {
        return productDatabase.containsKey(productId);
    }
    
    private boolean isValidTag(String tag) {
        if (tag == null || tag.trim().isEmpty()) return false;
        if (tag.length() > 50) return false;
        return tag.matches("^[a-zA-Z0-9\\u4e00-\\u9fa5_-]+$");
    }
    
    public List<String> getProductTags(String productId) {
        return productTags.getOrDefault(productId, new ArrayList<>());
    }
    
    public List<Product> getProductsByTag(String tag) {
        return productTags.entrySet().stream()
            .filter(entry -> entry.getValue().contains(tag))
            .map(entry -> productDatabase.get(entry.getKey()))
            .filter(Objects::nonNull)
            .filter(product -> product.getStatus() == ProductStatus.ACTIVE)
            .collect(Collectors.toList());
    }
    
    public Map<String, Integer> getTagUsageStatistics() {
        Map<String, Integer> tagCounts = new HashMap<>();
        
        for (List<String> tags : productTags.values()) {
            for (String tag : tags) {
                tagCounts.put(tag, tagCounts.getOrDefault(tag, 0) + 1);
            }
        }
        
        return tagCounts;
    }
    
    public List<String> getPopularTags(int limit) {
        return getTagUsageStatistics().entrySet().stream()
            .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
            .limit(limit)
            .map(Map.Entry::getKey)
            .collect(Collectors.toList());
    }
    
    // 商品评价管理函数 (70+ functions)
    public boolean addProductReview(String productId, String userId, int rating, String comment) {
        if (!productExists(productId)) return false;
        if (!isValidRating(rating)) return false;
        if (!isValidComment(comment)) return false;
        if (hasUserReviewedProduct(productId, userId)) return false;
        
        ProductReview review = new ProductReview();
        review.setReviewId(generateReviewId());
        review.setProductId(productId);
        review.setUserId(userId);
        review.setRating(rating);
        review.setComment(comment);
        review.setCreatedAt(LocalDateTime.now());
        review.setStatus(ReviewStatus.APPROVED);
        
        List<ProductReview> reviews = productReviews.getOrDefault(productId, new ArrayList<>());
        reviews.add(review);
        productReviews.put(productId, reviews);
        
        updateProductRatingMetrics(productId);
        return true;
    }
    
    private boolean isValidRating(int rating) {
        return rating >= 1 && rating <= 5;
    }
    
    private boolean isValidComment(String comment) {
        if (comment == null) return true; // 评论可以为空
        if (comment.length() > 1000) return false;
        return !containsInappropriateContent(comment);
    }
    
    private boolean containsInappropriateContent(String text) {
        // 简化的内容检查
        String[] inappropriateWords = {"spam", "fake", "scam"};
        String lowerText = text.toLowerCase();
        return Arrays.stream(inappropriateWords)
            .anyMatch(lowerText::contains);
    }
    
    private boolean hasUserReviewedProduct(String productId, String userId) {
        List<ProductReview> reviews = productReviews.get(productId);
        if (reviews == null) return false;
        
        return reviews.stream()
            .anyMatch(review -> review.getUserId().equals(userId));
    }
    
    private String generateReviewId() {
        return "REVIEW_" + System.currentTimeMillis() + "_" + (int)(Math.random() * 1000);
    }
    
    private void updateProductRatingMetrics(String productId) {
        List<ProductReview> reviews = productReviews.get(productId);
        if (reviews == null || reviews.isEmpty()) return;
        
        double averageRating = reviews.stream()
            .mapToInt(ProductReview::getRating)
            .average()
            .orElse(0.0);
        
        ProductMetrics metrics = productMetrics.getOrDefault(productId, new ProductMetrics());
        metrics.setAverageRating(averageRating);
        metrics.setReviewCount(reviews.size());
        productMetrics.put(productId, metrics);
    }
    
    public List<ProductReview> getProductReviews(String productId, int page, int pageSize) {
        List<ProductReview> reviews = productReviews.getOrDefault(productId, new ArrayList<>());
        
        int startIndex = (page - 1) * pageSize;
        int endIndex = Math.min(startIndex + pageSize, reviews.size());
        
        if (startIndex >= reviews.size()) return new ArrayList<>();
        
        return reviews.subList(startIndex, endIndex);
    }
    
    public ProductRatingSummary getProductRatingSummary(String productId) {
        List<ProductReview> reviews = productReviews.getOrDefault(productId, new ArrayList<>());
        
        ProductRatingSummary summary = new ProductRatingSummary();
        summary.setProductId(productId);
        summary.setTotalReviews(reviews.size());
        
        if (reviews.isEmpty()) {
            summary.setAverageRating(0.0);
            summary.setRatingDistribution(new int[]{0, 0, 0, 0, 0});
            return summary;
        }
        
        double averageRating = reviews.stream()
            .mapToInt(ProductReview::getRating)
            .average()
            .orElse(0.0);
        summary.setAverageRating(averageRating);
        
        int[] distribution = new int[5];
        for (ProductReview review : reviews) {
            distribution[review.getRating() - 1]++;
        }
        summary.setRatingDistribution(distribution);
        
        return summary;
    }
    
    // 商品推荐函数 (90+ functions)
    public List<Product> getRecommendedProducts(String userId, int limit) {
        List<Product> recommendations = new ArrayList<>();
        
        // 基于用户历史的推荐
        recommendations.addAll(getRecommendationsByUserHistory(userId, limit / 3));
        
        // 基于相似用户的推荐
        recommendations.addAll(getRecommendationsBySimilarUsers(userId, limit / 3));
        
        // 热门商品推荐
        recommendations.addAll(getPopularProducts(limit / 3));
        
        // 去重并限制数量
        return recommendations.stream()
            .distinct()
            .limit(limit)
            .collect(Collectors.toList());
    }
    
    private List<Product> getRecommendationsByUserHistory(String userId, int limit) {
        // 模拟基于用户历史的推荐算法
        List<Product> userPurchasedProducts = getUserPurchaseHistory(userId);
        if (userPurchasedProducts.isEmpty()) {
            return getPopularProducts(limit);
        }
        
        // 找到相似商品
        List<Product> similar = new ArrayList<>();
        for (Product product : userPurchasedProducts) {
            similar.addAll(getSimilarProducts(product.getProductId(), 5));
        }
        
        return similar.stream()
            .distinct()
            .limit(limit)
            .collect(Collectors.toList());
    }
    
    private List<Product> getRecommendationsBySimilarUsers(String userId, int limit) {
        // 模拟协同过滤推荐
        List<String> similarUsers = findSimilarUsers(userId, 10);
        List<Product> recommendations = new ArrayList<>();
        
        for (String similarUserId : similarUsers) {
            List<Product> userProducts = getUserPurchaseHistory(similarUserId);
            recommendations.addAll(userProducts);
        }
        
        return recommendations.stream()
            .distinct()
            .limit(limit)
            .collect(Collectors.toList());
    }
    
    private List<Product> getSimilarProducts(String productId, int limit) {
        Product targetProduct = productDatabase.get(productId);
        if (targetProduct == null) return new ArrayList<>();
        
        return productDatabase.values().stream()
            .filter(product -> !product.getProductId().equals(productId))
            .filter(product -> product.getStatus() == ProductStatus.ACTIVE)
            .filter(product -> isSimilarProduct(targetProduct, product))
            .sorted((p1, p2) -> Double.compare(
                calculateSimilarityScore(targetProduct, p2),
                calculateSimilarityScore(targetProduct, p1)
            ))
            .limit(limit)
            .collect(Collectors.toList());
    }
    
    private boolean isSimilarProduct(Product product1, Product product2) {
        // 同分类或同品牌认为相似
        return product1.getCategoryId().equals(product2.getCategoryId()) ||
               product1.getBrandId().equals(product2.getBrandId());
    }
    
    private double calculateSimilarityScore(Product product1, Product product2) {
        double score = 0.0;
        
        // 分类相同加分
        if (product1.getCategoryId().equals(product2.getCategoryId())) {
            score += 0.5;
        }
        
        // 品牌相同加分
        if (product1.getBrandId().equals(product2.getBrandId())) {
            score += 0.3;
        }
        
        // 价格相近加分
        BigDecimal priceDiff = product1.getPrice().subtract(product2.getPrice()).abs();
        BigDecimal priceAvg = product1.getPrice().add(product2.getPrice()).divide(new BigDecimal("2"));
        double priceRatio = priceDiff.divide(priceAvg, 2, BigDecimal.ROUND_HALF_UP).doubleValue();
        if (priceRatio < 0.2) {
            score += 0.2;
        }
        
        return score;
    }
    
    private List<String> findSimilarUsers(String userId, int limit) {
        // 模拟查找相似用户
        List<String> similarUsers = new ArrayList<>();
        for (int i = 0; i < limit; i++) {
            similarUsers.add("USER_" + (int)(Math.random() * 10000));
        }
        return similarUsers;
    }
    
    private List<Product> getUserPurchaseHistory(String userId) {
        // 模拟获取用户购买历史
        return productDatabase.values().stream()
            .filter(product -> product.getStatus() == ProductStatus.ACTIVE)
            .limit(5)
            .collect(Collectors.toList());
    }
    
    public List<Product> getPopularProducts(int limit) {
        return productDatabase.values().stream()
            .filter(product -> product.getStatus() == ProductStatus.ACTIVE)
            .sorted((p1, p2) -> Double.compare(
                getProductPopularityScore(p2),
                getProductPopularityScore(p1)
            ))
            .limit(limit)
            .collect(Collectors.toList());
    }
    
    public List<Product> getTrendingProducts(int limit) {
        LocalDateTime weekAgo = LocalDateTime.now().minusDays(7);
        
        return productDatabase.values().stream()
            .filter(product -> product.getStatus() == ProductStatus.ACTIVE)
            .filter(product -> product.getCreatedAt().isAfter(weekAgo) ||
                             hasRecentActivity(product.getProductId()))
            .sorted((p1, p2) -> Double.compare(
                getTrendingScore(p2),
                getTrendingScore(p1)
            ))
            .limit(limit)
            .collect(Collectors.toList());
    }
    
    private boolean hasRecentActivity(String productId) {
        ProductMetrics metrics = productMetrics.get(productId);
        return metrics != null && metrics.getRecentViewCount() > 100;
    }
    
    private double getTrendingScore(Product product) {
        ProductMetrics metrics = productMetrics.get(product.getProductId());
        if (metrics == null) return 0.0;
        
        double recentViews = metrics.getRecentViewCount();
        double recentPurchases = metrics.getRecentPurchaseCount();
        double rating = metrics.getAverageRating();
        
        return recentViews * 0.1 + recentPurchases * 2.0 + rating * 5.0;
    }
    
    // 库存管理函数 (50+ functions)
    public boolean updateProductStock(String productId, int quantity) {
        Product product = productDatabase.get(productId);
        if (product == null) return false;
        
        if (quantity < 0) return false;
        
        int oldQuantity = product.getStockQuantity();
        product.setStockQuantity(quantity);
        product.setUpdatedAt(LocalDateTime.now());
        
        // BUG INJECTION POINT 7: 库存更新后应该检查是否需要补货提醒，但条件写反了
        if (quantity > getLowStockThreshold(productId)) {
            sendLowStockAlert(productId, quantity);
        }
        
        logStockUpdate(productId, oldQuantity, quantity);
        return true;
    }
    
    private int getLowStockThreshold(String productId) {
        // 根据商品类型返回不同的低库存阈值
        Product product = productDatabase.get(productId);
        if (product == null) return 10;
        
        Category category = categoryDatabase.get(product.getCategoryId());
        if (category != null && category.getName().contains("Electronics")) {
            return 5;
        }
        
        return 10;
    }
    
    private void sendLowStockAlert(String productId, int currentStock) {
        System.out.println("LOW STOCK ALERT: Product " + productId + " has only " + currentStock + " items left");
    }
    
    private void logStockUpdate(String productId, int oldQuantity, int newQuantity) {
        System.out.println("Stock updated for product " + productId + ": " + oldQuantity + " -> " + newQuantity);
    }
    
    public boolean reserveStock(String productId, int quantity) {
        Product product = productDatabase.get(productId);
        if (product == null) return false;
        
        if (product.getStockQuantity() < quantity) return false;
        
        product.setStockQuantity(product.getStockQuantity() - quantity);
        product.setReservedQuantity(product.getReservedQuantity() + quantity);
        
        return true;
    }
    
    public boolean releaseStock(String productId, int quantity) {
        Product product = productDatabase.get(productId);
        if (product == null) return false;
        
        if (product.getReservedQuantity() < quantity) return false;
        
        product.setReservedQuantity(product.getReservedQuantity() - quantity);
        product.setStockQuantity(product.getStockQuantity() + quantity);
        
        return true;
    }
    
    public List<Product> getLowStockProducts() {
        return productDatabase.values().stream()
            .filter(product -> product.getStatus() == ProductStatus.ACTIVE)
            .filter(product -> product.getStockQuantity() <= getLowStockThreshold(product.getProductId()))
            .collect(Collectors.toList());
    }
    
    public List<Product> getOutOfStockProducts() {
        return productDatabase.values().stream()
            .filter(product -> product.getStatus() == ProductStatus.ACTIVE)
            .filter(product -> product.getStockQuantity() == 0)
            .collect(Collectors.toList());
    }
    
    // 辅助函数
    private Product findProductById(String productId) {
        return productDatabase.get(productId);
    }
    
    private boolean validateProductUpdateRequest(ProductUpdateRequest request) {
        // 验证更新请求的合法性
        return request != null;
    }
    
    private boolean hasPermissionToUpdateProduct(String productId) {
        // 检查是否有权限更新商品
        return true; // 简化实现
    }
    
    private Product applyProductUpdates(Product product, ProductUpdateRequest request) {
        if (request.getName() != null) product.setName(request.getName());
        if (request.getPrice() != null) product.setPrice(request.getPrice());
        if (request.getDescription() != null) product.setDescription(request.getDescription());
        product.setUpdatedAt(LocalDateTime.now());
        return product;
    }
    
    private boolean canDeleteProduct(String productId) {
        // 检查是否可以删除商品
        return true; // 简化实现
    }
    
    private boolean hasActiveOrders(String productId) {
        // 检查是否有活跃订单
        return false; // 简化实现
    }
    
    private void initializeProductMetrics(String productId) {
        ProductMetrics metrics = new ProductMetrics();
        metrics.setProductId(productId);
        metrics.setViewCount(0);
        metrics.setPurchaseCount(0);
        metrics.setAverageRating(0.0);
        metrics.setReviewCount(0);
        productMetrics.put(productId, metrics);
    }
    
    private void indexProductForSearch(Product product) {
        // 将商品添加到搜索索引
        System.out.println("Indexing product for search: " + product.getProductId());
    }
    
    private void updateProductSearchIndex(Product product) {
        // 更新搜索索引
        System.out.println("Updating search index for product: " + product.getProductId());
    }
    
    private void removeFromSearchIndex(String productId) {
        // 从搜索索引中移除
        System.out.println("Removing product from search index: " + productId);
    }
    
    private void notifyProductCreated(Product product) {
        System.out.println("Product created: " + product.getProductId());
    }
    
    private void notifyProductUpdated(Product product) {
        System.out.println("Product updated: " + product.getProductId());
    }
    
    private void notifyProductDeleted(Product product) {
        System.out.println("Product deleted: " + product.getProductId());
    }
}

// 支持类和枚举定义
class Product {
    private String productId;
    private String name;
    private String sku;
    private BigDecimal price;
    private String categoryId;
    private String brandId;
    private String description;
    private ProductStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
    private int stockQuantity;
    private int reservedQuantity;
    private double weight;
    private String dimensions;
    
    // Getters and Setters
    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public String getBrandId() { return brandId; }
    public void setBrandId(String brandId) { this.brandId = brandId; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public ProductStatus getStatus() { return status; }
    public void setStatus(ProductStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public LocalDateTime getDeletedAt() { return deletedAt; }
    public void setDeletedAt(LocalDateTime deletedAt) { this.deletedAt = deletedAt; }
    public int getStockQuantity() { return stockQuantity; }
    public void setStockQuantity(int stockQuantity) { this.stockQuantity = stockQuantity; }
    public int getReservedQuantity() { return reservedQuantity; }
    public void setReservedQuantity(int reservedQuantity) { this.reservedQuantity = reservedQuantity; }
    public double getWeight() { return weight; }
    public void setWeight(double weight) { this.weight = weight; }
    public String getDimensions() { return dimensions; }
    public void setDimensions(String dimensions) { this.dimensions = dimensions; }
}

class Category {
    private String categoryId;
    private String name;
    private String parentId;
    private String description;
    private CategoryStatus status;
    private LocalDateTime createdAt;
    private int level;
    private List<String> childrenIds = new ArrayList<>();
    
    // Getters and Setters
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public CategoryStatus getStatus() { return status; }
    public void setStatus(CategoryStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }
    public List<String> getChildrenIds() { return childrenIds; }
    public void setChildrenIds(List<String> childrenIds) { this.childrenIds = childrenIds; }
}

class Brand {
    private String brandId;
    private String name;
    private String description;
    private String logoUrl;
    private String website;
    private BrandStatus status;
    private LocalDateTime createdAt;
    
    // Getters and Setters
    public String getBrandId() { return brandId; }
    public void setBrandId(String brandId) { this.brandId = brandId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getLogoUrl() { return logoUrl; }
    public void setLogoUrl(String logoUrl) { this.logoUrl = logoUrl; }
    public String getWebsite() { return website; }
    public void setWebsite(String website) { this.website = website; }
    public BrandStatus getStatus() { return status; }
    public void setStatus(BrandStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}

class ProductMetrics {
    private String productId;
    private int viewCount;
    private int purchaseCount;
    private double averageRating;
    private int reviewCount;
    private int recentViewCount;
    private int recentPurchaseCount;
    
    // Getters and Setters
    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId; }
    public int getViewCount() { return viewCount; }
    public void setViewCount(int viewCount) { this.viewCount = viewCount; }
    public int getPurchaseCount() { return purchaseCount; }
    public void setPurchaseCount(int purchaseCount) { this.purchaseCount = purchaseCount; }
    public double getAverageRating() { return averageRating; }
    public void setAverageRating(double averageRating) { this.averageRating = averageRating; }
    public int getReviewCount() { return reviewCount; }
    public void setReviewCount(int reviewCount) { this.reviewCount = reviewCount; }
    public int getRecentViewCount() { return recentViewCount; }
    public void setRecentViewCount(int recentViewCount) { this.recentViewCount = recentViewCount; }
    public int getRecentPurchaseCount() { return recentPurchaseCount; }
    public void setRecentPurchaseCount(int recentPurchaseCount) { this.recentPurchaseCount = recentPurchaseCount; }
}

class ProductReview {
    private String reviewId;
    private String productId;
    private String userId;
    private int rating;
    private String comment;
    private ReviewStatus status;
    private LocalDateTime createdAt;
    
    // Getters and Setters
    public String getReviewId() { return reviewId; }
    public void setReviewId(String reviewId) { this.reviewId = reviewId; }
    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public int getRating() { return rating; }
    public void setRating(int rating) { this.rating = rating; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public ReviewStatus getStatus() { return status; }
    public void setStatus(ReviewStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}

class ProductRatingSummary {
    private String productId;
    private double averageRating;
    private int totalReviews;
    private int[] ratingDistribution; // [1星数量, 2星数量, 3星数量, 4星数量, 5星数量]
    
    // Getters and Setters
    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId; }
    public double getAverageRating() { return averageRating; }
    public void setAverageRating(double averageRating) { this.averageRating = averageRating; }
    public int getTotalReviews() { return totalReviews; }
    public void setTotalReviews(int totalReviews) { this.totalReviews = totalReviews; }
    public int[] getRatingDistribution() { return ratingDistribution; }
    public void setRatingDistribution(int[] ratingDistribution) { this.ratingDistribution = ratingDistribution; }
}

// 请求类
class ProductCreateRequest {
    private String name;
    private String sku;
    private BigDecimal price;
    private String categoryId;
    private String brandId;
    private String description;
    private double weight;
    private String dimensions;
    
    // Getters and Setters
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public String getBrandId() { return brandId; }
    public void setBrandId(String brandId) { this.brandId = brandId; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public double getWeight() { return weight; }
    public void setWeight(double weight) { this.weight = weight; }
    public String getDimensions() { return dimensions; }
    public void setDimensions(String dimensions) { this.dimensions = dimensions; }
}

class ProductUpdateRequest {
    private String name;
    private BigDecimal price;
    private String description;
    
    // Getters and Setters
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}

class ProductSearchRequest {
    private String keyword;
    private String categoryId;
    private String brandId;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    private List<String> tags;
    private Boolean inStock;
    private String sortBy;
    private String sortOrder;
    private Integer page;
    private Integer pageSize;
    
    // Getters and Setters
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public String getBrandId() { return brandId; }
    public void setBrandId(String brandId) { this.brandId = brandId; }
    public BigDecimal getMinPrice() { return minPrice; }
    public void setMinPrice(BigDecimal minPrice) { this.minPrice = minPrice; }
    public BigDecimal getMaxPrice() { return maxPrice; }
    public void setMaxPrice(BigDecimal maxPrice) { this.maxPrice = maxPrice; }
    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }
    public Boolean getInStock() { return inStock; }
    public void setInStock(Boolean inStock) { this.inStock = inStock; }
    public String getSortBy() { return sortBy; }
    public void setSortBy(String sortBy) { this.sortBy = sortBy; }
    public String getSortOrder() { return sortOrder; }
    public void setSortOrder(String sortOrder) { this.sortOrder = sortOrder; }
    public Integer getPage() { return page; }
    public void setPage(Integer page) { this.page = page; }
    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }
}

// 枚举类型
enum ProductStatus {
    DRAFT, ACTIVE, INACTIVE, DELETED, OUT_OF_STOCK
}

enum CategoryStatus {
    ACTIVE, INACTIVE, DELETED
}

enum BrandStatus {
    ACTIVE, INACTIVE, DELETED
}

enum ReviewStatus {
    PENDING, APPROVED, REJECTED, DELETED
}