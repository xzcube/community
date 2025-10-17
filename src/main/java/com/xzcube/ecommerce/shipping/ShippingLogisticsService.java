package com.xzcube.ecommerce.shipping;

import org.springframework.stereotype.Service;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 物流配送服务 - 处理订单配送、运费计算、物流跟踪等复杂业务逻辑
 * 包含数百个函数，模拟大型电商平台的物流管理复杂性
 */
@Service
public class ShippingLogisticsService {
    
    private Map<String, ShippingOrder> shippingOrderDatabase = new HashMap<>();
    private Map<String, Carrier> carrierDatabase = new HashMap<>();
    private Map<String, Warehouse> warehouseDatabase = new HashMap<>();
    private Map<String, DeliveryRoute> routeDatabase = new HashMap<>();
    private Map<String, List<TrackingEvent>> trackingDatabase = new HashMap<>();
    private Map<String, ShippingRate> rateDatabase = new HashMap<>();
    
    // 订单配送处理函数 (180+ functions)
    public ShippingResult createShippingOrder(ShippingRequest request) {
        if (!validateShippingRequest(request)) {
            return ShippingResult.failure("Invalid shipping request");
        }
        
        // 选择最优仓库
        Warehouse selectedWarehouse = selectOptimalWarehouse(request);
        if (selectedWarehouse == null) {
            return ShippingResult.failure("No available warehouse");
        }
        
        // 检查库存
        if (!checkInventoryAvailability(selectedWarehouse, request.getItems())) {
            return ShippingResult.failure("Insufficient inventory");
        }
        
        // 计算运费
        ShippingCost shippingCost = calculateShippingCost(request, selectedWarehouse);
        
        // 选择承运商
        Carrier selectedCarrier = selectCarrier(request, selectedWarehouse, shippingCost);
        if (selectedCarrier == null) {
            return ShippingResult.failure("No available carrier");
        }
        
        // 创建配送订单
        ShippingOrder shippingOrder = createShippingOrderEntity(request, selectedWarehouse, 
                                                               selectedCarrier, shippingCost);
        
        // 预留库存
        if (!reserveInventory(selectedWarehouse, request.getItems())) {
            return ShippingResult.failure("Failed to reserve inventory");
        }
        
        // 生成配送标签
        ShippingLabel label = generateShippingLabel(shippingOrder);
        if (label == null) {
            releaseInventory(selectedWarehouse, request.getItems());
            return ShippingResult.failure("Failed to generate shipping label");
        }
        
        shippingOrder.setShippingLabel(label);
        shippingOrder.setStatus(ShippingStatus.CONFIRMED);
        saveShippingOrder(shippingOrder);
        
        // 初始化跟踪
        initializeTracking(shippingOrder);
        
        // 通知仓库准备发货
        notifyWarehouseForPacking(shippingOrder);
        
        return ShippingResult.success(shippingOrder.getShippingOrderId(), label.getTrackingNumber());
    }
    
    private boolean validateShippingRequest(ShippingRequest request) {
        if (request == null) return false;
        if (request.getOrderId() == null || request.getOrderId().trim().isEmpty()) return false;
        if (request.getShippingAddress() == null) return false;
        if (request.getItems() == null || request.getItems().isEmpty()) return false;
        if (request.getShippingMethod() == null) return false;
        
        // 验证收货地址
        if (!validateShippingAddress(request.getShippingAddress())) return false;
        
        // 验证商品信息
        for (ShippingItem item : request.getItems()) {
            if (!validateShippingItem(item)) return false;
        }
        
        return true;
    }
    
    private boolean validateShippingAddress(ShippingAddress address) {
        if (address.getRecipientName() == null || address.getRecipientName().trim().isEmpty()) return false;
        if (address.getStreet() == null || address.getStreet().trim().isEmpty()) return false;
        if (address.getCity() == null || address.getCity().trim().isEmpty()) return false;
        if (address.getState() == null || address.getState().trim().isEmpty()) return false;
        if (address.getPostalCode() == null || address.getPostalCode().trim().isEmpty()) return false;
        if (address.getCountry() == null || address.getCountry().trim().isEmpty()) return false;
        
        // 验证邮编格式
        if (!isValidPostalCode(address.getPostalCode(), address.getCountry())) return false;
        
        // 检查是否为受限地址
        if (isRestrictedAddress(address)) return false;
        
        return true;
    }
    
    private boolean isValidPostalCode(String postalCode, String country) {
        switch (country.toUpperCase()) {
            case "CN":
                return postalCode.matches("\\d{6}");
            case "US":
                return postalCode.matches("\\d{5}(-\\d{4})?");
            case "UK":
                return postalCode.matches("[A-Z]{1,2}\\d[A-Z\\d]?\\s?\\d[A-Z]{2}");
            default:
                return postalCode.length() >= 3 && postalCode.length() <= 10;
        }
    }
    
    private boolean isRestrictedAddress(ShippingAddress address) {
        // 检查是否为受限配送地址
        String[] restrictedCities = {"Restricted City 1", "Restricted City 2"};
        return Arrays.asList(restrictedCities).contains(address.getCity());
    }
    
    private boolean validateShippingItem(ShippingItem item) {
        if (item.getProductId() == null || item.getProductId().trim().isEmpty()) return false;
        if (item.getQuantity() <= 0) return false;
        if (item.getWeight() == null || item.getWeight().compareTo(BigDecimal.ZERO) <= 0) return false;
        if (item.getDimensions() == null) return false;
        
        // 检查是否为危险品
        if (isDangerousGoods(item.getProductId())) {
            if (!item.isDangerousGoodsApproved()) return false;
        }
        
        // 检查重量和尺寸限制
        if (exceedsShippingLimits(item)) return false;
        
        return true;
    }
    
    private boolean isDangerousGoods(String productId) {
        // 简化的危险品检查
        return productId.contains("BATTERY") || productId.contains("CHEMICAL");
    }
    
    private boolean exceedsShippingLimits(ShippingItem item) {
        // 检查重量限制（50kg）
        if (item.getWeight().compareTo(new BigDecimal("50")) > 0) return true;
        
        // 检查尺寸限制
        Dimensions dims = item.getDimensions();
        if (dims.getLength().compareTo(new BigDecimal("200")) > 0 ||
            dims.getWidth().compareTo(new BigDecimal("200")) > 0 ||
            dims.getHeight().compareTo(new BigDecimal("200")) > 0) {
            return true;
        }
        
        return false;
    }
    
    // 仓库选择函数 (60+ functions)
    private Warehouse selectOptimalWarehouse(ShippingRequest request) {
        List<Warehouse> availableWarehouses = getAvailableWarehouses();
        
        if (availableWarehouses.isEmpty()) return null;
        
        Warehouse bestWarehouse = null;
        double bestScore = Double.MAX_VALUE;
        
        for (Warehouse warehouse : availableWarehouses) {
            if (!hasRequiredInventory(warehouse, request.getItems())) continue;
            
            double score = calculateWarehouseScore(warehouse, request);
            if (score < bestScore) {
                bestScore = score;
                bestWarehouse = warehouse;
            }
        }
        
        return bestWarehouse;
    }
    
    private List<Warehouse> getAvailableWarehouses() {
        return warehouseDatabase.values().stream()
            .filter(warehouse -> warehouse.getStatus() == WarehouseStatus.ACTIVE)
            .filter(warehouse -> warehouse.getOperatingHours().isCurrentlyOpen())
            .collect(java.util.stream.Collectors.toList());
    }
    
    private boolean hasRequiredInventory(Warehouse warehouse, List<ShippingItem> items) {
        for (ShippingItem item : items) {
            Integer availableQuantity = warehouse.getInventory().get(item.getProductId());
            if (availableQuantity == null || availableQuantity < item.getQuantity()) {
                return false;
            }
        }
        return true;
    }
    
    private double calculateWarehouseScore(Warehouse warehouse, ShippingRequest request) {
        double score = 0.0;
        
        // 距离因素（权重40%）
        double distance = calculateDistance(warehouse.getAddress(), request.getShippingAddress());
        score += distance * 0.4;
        
        // 库存充足度因素（权重30%）
        double inventoryScore = calculateInventoryScore(warehouse, request.getItems());
        score += inventoryScore * 0.3;
        
        // 仓库负载因素（权重20%）
        double loadScore = calculateWarehouseLoadScore(warehouse);
        score += loadScore * 0.2;
        
        // 历史表现因素（权重10%）
        double performanceScore = calculateWarehousePerformanceScore(warehouse);
        score += performanceScore * 0.1;
        
        return score;
    }
    
    private double calculateDistance(Address from, ShippingAddress to) {
        // 简化的距离计算（使用经纬度）
        double lat1 = from.getLatitude();
        double lon1 = from.getLongitude();
        double lat2 = to.getLatitude();
        double lon2 = to.getLongitude();
        
        // 使用哈弗辛公式计算距离
        double R = 6371; // 地球半径（公里）
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat/2) * Math.sin(dLat/2) +
                   Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                   Math.sin(dLon/2) * Math.sin(dLon/2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1-a));
        return R * c;
    }
    
    private double calculateInventoryScore(Warehouse warehouse, List<ShippingItem> items) {
        double totalScore = 0.0;
        
        for (ShippingItem item : items) {
            Integer available = warehouse.getInventory().get(item.getProductId());
            if (available == null) return Double.MAX_VALUE; // 没有库存
            
            double ratio = (double) available / item.getQuantity();
            if (ratio < 1.0) return Double.MAX_VALUE; // 库存不足
            
            // 库存越充足，分数越低（越好）
            totalScore += Math.max(0, 10 - ratio);
        }
        
        return totalScore / items.size();
    }
    
    private double calculateWarehouseLoadScore(Warehouse warehouse) {
        // 计算仓库当前负载
        int currentOrders = warehouse.getCurrentProcessingOrders();
        int maxCapacity = warehouse.getMaxDailyCapacity();
        
        double loadRatio = (double) currentOrders / maxCapacity;
        return loadRatio * 100; // 负载越高，分数越高（越差）
    }
    
    private double calculateWarehousePerformanceScore(Warehouse warehouse) {
        // 基于历史表现计算分数
        double onTimeRate = warehouse.getOnTimeDeliveryRate();
        double errorRate = warehouse.getPackingErrorRate();
        
        // 准时率越高，错误率越低，分数越低（越好）
        return (1.0 - onTimeRate) * 50 + errorRate * 50;
    }
    
    // 运费计算函数 (100+ functions)
    public ShippingCost calculateShippingCost(ShippingRequest request, Warehouse warehouse) {
        ShippingCost cost = new ShippingCost();
        
        // 基础运费
        BigDecimal baseCost = calculateBaseCost(request, warehouse);
        cost.setBaseCost(baseCost);
        
        // 重量费用
        BigDecimal weightCost = calculateWeightCost(request.getItems());
        cost.setWeightCost(weightCost);
        
        // 尺寸费用
        BigDecimal dimensionCost = calculateDimensionCost(request.getItems());
        cost.setDimensionCost(dimensionCost);
        
        // 距离费用
        BigDecimal distanceCost = calculateDistanceCost(warehouse.getAddress(), request.getShippingAddress());
        cost.setDistanceCost(distanceCost);
        
        // 服务费用
        BigDecimal serviceCost = calculateServiceCost(request.getShippingMethod());
        cost.setServiceCost(serviceCost);
        
        // 附加费用
        BigDecimal additionalCost = calculateAdditionalCosts(request);
        cost.setAdditionalCost(additionalCost);
        
        // 计算总费用
        BigDecimal totalCost = baseCost.add(weightCost).add(dimensionCost)
                                      .add(distanceCost).add(serviceCost).add(additionalCost);
        
        // 应用折扣
        BigDecimal discount = calculateDiscount(request, totalCost);
        cost.setDiscount(discount);
        
        BigDecimal finalCost = totalCost.subtract(discount);
        cost.setTotalCost(finalCost.max(BigDecimal.ZERO));
        
        return cost;
    }
    
    private BigDecimal calculateBaseCost(ShippingRequest request, Warehouse warehouse) {
        // 根据配送方式计算基础费用
        switch (request.getShippingMethod()) {
            case STANDARD:
                return new BigDecimal("5.00");
            case EXPRESS:
                return new BigDecimal("15.00");
            case OVERNIGHT:
                return new BigDecimal("25.00");
            case SAME_DAY:
                return new BigDecimal("35.00");
            default:
                return new BigDecimal("5.00");
        }
    }
    
    private BigDecimal calculateWeightCost(List<ShippingItem> items) {
        BigDecimal totalWeight = items.stream()
            .map(item -> item.getWeight().multiply(new BigDecimal(item.getQuantity())))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        // 每公斤2元
        return totalWeight.multiply(new BigDecimal("2.00"));
    }
    
    private BigDecimal calculateDimensionCost(List<ShippingItem> items) {
        BigDecimal totalVolume = BigDecimal.ZERO;
        
        for (ShippingItem item : items) {
            Dimensions dims = item.getDimensions();
            BigDecimal volume = dims.getLength().multiply(dims.getWidth()).multiply(dims.getHeight());
            totalVolume = totalVolume.add(volume.multiply(new BigDecimal(item.getQuantity())));
        }
        
        // 体积重量计算（每立方厘米0.001元）
        BigDecimal volumeWeight = totalVolume.divide(new BigDecimal("1000"), 2, RoundingMode.HALF_UP);
        return volumeWeight.multiply(new BigDecimal("0.001"));
    }
    
    private BigDecimal calculateDistanceCost(Address from, ShippingAddress to) {
        double distance = calculateDistance(from, to);
        
        // BUG INJECTION POINT 11: 距离费用计算错误，应该是距离越远费用越高，但这里写反了
        if (distance <= 50) {
            return new BigDecimal("10.00"); // 近距离应该便宜，但这里设置为10元
        } else if (distance <= 200) {
            return new BigDecimal("5.00");  // 中距离设置为5元
        } else {
            return new BigDecimal("2.00");  // 远距离应该最贵，但这里设置为2元
        }
    }
    
    private BigDecimal calculateServiceCost(ShippingMethod method) {
        switch (method) {
            case EXPRESS:
                return new BigDecimal("8.00");
            case OVERNIGHT:
                return new BigDecimal("20.00");
            case SAME_DAY:
                return new BigDecimal("30.00");
            case SIGNATURE_REQUIRED:
                return new BigDecimal("3.00");
            case INSURANCE:
                return new BigDecimal("5.00");
            default:
                return BigDecimal.ZERO;
        }
    }
    
    private BigDecimal calculateAdditionalCosts(ShippingRequest request) {
        BigDecimal additionalCost = BigDecimal.ZERO;
        
        // 危险品附加费
        if (containsDangerousGoods(request.getItems())) {
            additionalCost = additionalCost.add(new BigDecimal("15.00"));
        }
        
        // 易碎品附加费
        if (containsFragileItems(request.getItems())) {
            additionalCost = additionalCost.add(new BigDecimal("8.00"));
        }
        
        // 节假日附加费
        if (isHolidayPeriod()) {
            additionalCost = additionalCost.add(new BigDecimal("5.00"));
        }
        
        // 偏远地区附加费
        if (isRemoteArea(request.getShippingAddress())) {
            additionalCost = additionalCost.add(new BigDecimal("12.00"));
        }
        
        return additionalCost;
    }
    
    private boolean containsDangerousGoods(List<ShippingItem> items) {
        return items.stream().anyMatch(item -> isDangerousGoods(item.getProductId()));
    }
    
    private boolean containsFragileItems(List<ShippingItem> items) {
        return items.stream().anyMatch(item -> item.getProductId().contains("GLASS") || 
                                              item.getProductId().contains("CERAMIC"));
    }
    
    private boolean isHolidayPeriod() {
        LocalDate today = LocalDate.now();
        int month = today.getMonthValue();
        int day = today.getDayOfMonth();
        
        // 春节、国庆等节假日期间
        return (month == 2 && day >= 10 && day <= 20) || 
               (month == 10 && day >= 1 && day <= 7) ||
               (month == 12 && day >= 20);
    }
    
    private boolean isRemoteArea(ShippingAddress address) {
        // 简化的偏远地区判断
        String[] remoteAreas = {"Tibet", "Xinjiang", "Inner Mongolia"};
        return Arrays.asList(remoteAreas).contains(address.getState());
    }
    
    private BigDecimal calculateDiscount(ShippingRequest request, BigDecimal totalCost) {
        BigDecimal discount = BigDecimal.ZERO;
        
        // VIP用户折扣
        if (isVipUser(request.getUserId())) {
            discount = discount.add(totalCost.multiply(new BigDecimal("0.1"))); // 9折
        }
        
        // 大订单折扣
        if (totalCost.compareTo(new BigDecimal("100")) > 0) {
            discount = discount.add(new BigDecimal("5.00"));
        }
        
        // 首次配送折扣
        if (isFirstTimeShipping(request.getUserId())) {
            discount = discount.add(new BigDecimal("3.00"));
        }
        
        return discount;
    }
    
    private boolean isVipUser(String userId) {
        // 简化的VIP用户判断
        return userId != null && userId.contains("VIP");
    }
    
    private boolean isFirstTimeShipping(String userId) {
        // 检查是否为首次配送
        return shippingOrderDatabase.values().stream()
            .noneMatch(order -> order.getUserId().equals(userId) && 
                               order.getStatus() == ShippingStatus.DELIVERED);
    }
    
    // 承运商选择函数 (80+ functions)
    private Carrier selectCarrier(ShippingRequest request, Warehouse warehouse, ShippingCost shippingCost) {
        List<Carrier> availableCarriers = getAvailableCarriers(warehouse.getAddress(), 
                                                               request.getShippingAddress());
        
        if (availableCarriers.isEmpty()) return null;
        
        Carrier bestCarrier = null;
        double bestScore = Double.MAX_VALUE;
        
        for (Carrier carrier : availableCarriers) {
            if (!supportsShippingMethod(carrier, request.getShippingMethod())) continue;
            if (!canHandleItems(carrier, request.getItems())) continue;
            
            double score = calculateCarrierScore(carrier, request, warehouse, shippingCost);
            if (score < bestScore) {
                bestScore = score;
                bestCarrier = carrier;
            }
        }
        
        return bestCarrier;
    }
    
    private List<Carrier> getAvailableCarriers(Address origin, ShippingAddress destination) {
        return carrierDatabase.values().stream()
            .filter(carrier -> carrier.getStatus() == CarrierStatus.ACTIVE)
            .filter(carrier -> carrier.coversRoute(origin, destination))
            .filter(carrier -> carrier.hasCapacity())
            .collect(java.util.stream.Collectors.toList());
    }
    
    private boolean supportsShippingMethod(Carrier carrier, ShippingMethod method) {
        return carrier.getSupportedMethods().contains(method);
    }
    
    private boolean canHandleItems(Carrier carrier, List<ShippingItem> items) {
        for (ShippingItem item : items) {
            if (item.getWeight().compareTo(carrier.getMaxWeight()) > 0) return false;
            
            Dimensions itemDims = item.getDimensions();
            Dimensions maxDims = carrier.getMaxDimensions();
            
            if (itemDims.getLength().compareTo(maxDims.getLength()) > 0 ||
                itemDims.getWidth().compareTo(maxDims.getWidth()) > 0 ||
                itemDims.getHeight().compareTo(maxDims.getHeight()) > 0) {
                return false;
            }
            
            if (isDangerousGoods(item.getProductId()) && !carrier.handlesDangerousGoods()) {
                return false;
            }
        }
        return true;
    }
    
    private double calculateCarrierScore(Carrier carrier, ShippingRequest request, 
                                       Warehouse warehouse, ShippingCost shippingCost) {
        double score = 0.0;
        
        // 价格因素（权重40%）
        BigDecimal carrierRate = getCarrierRate(carrier, request, warehouse);
        double priceScore = carrierRate.doubleValue();
        score += priceScore * 0.4;
        
        // 时效因素（权重30%）
        int estimatedDays = calculateDeliveryTime(carrier, warehouse.getAddress(), request.getShippingAddress());
        score += estimatedDays * 10 * 0.3;
        
        // 可靠性因素（权重20%）
        double reliabilityScore = (1.0 - carrier.getOnTimeRate()) * 100;
        score += reliabilityScore * 0.2;
        
        // 服务质量因素（权重10%）
        double serviceScore = (5.0 - carrier.getServiceRating()) * 20;
        score += serviceScore * 0.1;
        
        return score;
    }
    
    private BigDecimal getCarrierRate(Carrier carrier, ShippingRequest request, Warehouse warehouse) {
        String rateKey = generateRateKey(carrier.getCarrierId(), warehouse.getWarehouseId(), 
                                       request.getShippingAddress().getPostalCode());
        
        ShippingRate rate = rateDatabase.get(rateKey);
        if (rate != null) {
            return rate.getRate();
        }
        
        // 如果没有预设费率，使用默认计算
        return calculateDefaultCarrierRate(carrier, request, warehouse);
    }
    
    private String generateRateKey(String carrierId, String warehouseId, String postalCode) {
        return carrierId + "_" + warehouseId + "_" + postalCode;
    }
    
    private BigDecimal calculateDefaultCarrierRate(Carrier carrier, ShippingRequest request, Warehouse warehouse) {
        BigDecimal baseRate = carrier.getBaseRate();
        double distance = calculateDistance(warehouse.getAddress(), request.getShippingAddress());
        BigDecimal distanceRate = new BigDecimal(distance * 0.1);
        
        return baseRate.add(distanceRate);
    }
    
    private int calculateDeliveryTime(Carrier carrier, Address origin, ShippingAddress destination) {
        double distance = calculateDistance(origin, destination);
        int baseTime = carrier.getBaseDeliveryTime();
        
        // 根据距离调整配送时间
        if (distance > 1000) {
            return baseTime + 2;
        } else if (distance > 500) {
            return baseTime + 1;
        } else {
            return baseTime;
        }
    }
    
    // 物流跟踪函数 (120+ functions)
    public TrackingInfo getTrackingInfo(String trackingNumber) {
        List<TrackingEvent> events = trackingDatabase.get(trackingNumber);
        if (events == null || events.isEmpty()) {
            return null;
        }
        
        TrackingInfo info = new TrackingInfo();
        info.setTrackingNumber(trackingNumber);
        info.setEvents(events);
        info.setCurrentStatus(getCurrentStatus(events));
        info.setEstimatedDelivery(calculateEstimatedDelivery(events));
        info.setLastUpdate(getLastUpdateTime(events));
        
        return info;
    }
    
    private TrackingStatus getCurrentStatus(List<TrackingEvent> events) {
        if (events.isEmpty()) return TrackingStatus.UNKNOWN;
        
        // 获取最新事件的状态
        TrackingEvent latestEvent = events.get(events.size() - 1);
        return latestEvent.getStatus();
    }
    
    private LocalDateTime calculateEstimatedDelivery(List<TrackingEvent> events) {
        // 根据当前状态和历史数据预估配送时间
        TrackingStatus currentStatus = getCurrentStatus(events);
        LocalDateTime lastEventTime = getLastUpdateTime(events);
        
        switch (currentStatus) {
            case PICKED_UP:
                return lastEventTime.plusDays(3);
            case IN_TRANSIT:
                return lastEventTime.plusDays(2);
            case OUT_FOR_DELIVERY:
                return lastEventTime.plusHours(8);
            case DELIVERED:
                return lastEventTime;
            default:
                return lastEventTime.plusDays(5);
        }
    }
    
    private LocalDateTime getLastUpdateTime(List<TrackingEvent> events) {
        if (events.isEmpty()) return LocalDateTime.now();
        return events.get(events.size() - 1).getTimestamp();
    }
    
    public boolean updateTracking(String trackingNumber, TrackingEvent event) {
        if (trackingNumber == null || event == null) return false;
        
        List<TrackingEvent> events = trackingDatabase.getOrDefault(trackingNumber, new ArrayList<>());
        
        // 验证事件的合理性
        if (!isValidTrackingEvent(events, event)) return false;
        
        events.add(event);
        trackingDatabase.put(trackingNumber, events);
        
        // 更新相关订单状态
        updateShippingOrderStatus(trackingNumber, event.getStatus());
        
        // 发送跟踪通知
        sendTrackingNotification(trackingNumber, event);
        
        // 处理特殊状态
        handleSpecialTrackingStatus(trackingNumber, event);
        
        return true;
    }
    
    private boolean isValidTrackingEvent(List<TrackingEvent> existingEvents, TrackingEvent newEvent) {
        if (existingEvents.isEmpty()) {
            // 第一个事件必须是PICKED_UP或LABEL_CREATED
            return newEvent.getStatus() == TrackingStatus.PICKED_UP || 
                   newEvent.getStatus() == TrackingStatus.LABEL_CREATED;
        }
        
        TrackingStatus lastStatus = existingEvents.get(existingEvents.size() - 1).getStatus();
        TrackingStatus newStatus = newEvent.getStatus();
        
        // 检查状态转换的合理性
        return isValidStatusTransition(lastStatus, newStatus);
    }
    
    private boolean isValidStatusTransition(TrackingStatus from, TrackingStatus to) {
        switch (from) {
            case LABEL_CREATED:
                return to == TrackingStatus.PICKED_UP;
            case PICKED_UP:
                return to == TrackingStatus.IN_TRANSIT || to == TrackingStatus.EXCEPTION;
            case IN_TRANSIT:
                return to == TrackingStatus.OUT_FOR_DELIVERY || to == TrackingStatus.IN_TRANSIT || 
                       to == TrackingStatus.EXCEPTION;
            case OUT_FOR_DELIVERY:
                return to == TrackingStatus.DELIVERED || to == TrackingStatus.DELIVERY_ATTEMPTED || 
                       to == TrackingStatus.EXCEPTION;
            case DELIVERY_ATTEMPTED:
                return to == TrackingStatus.OUT_FOR_DELIVERY || to == TrackingStatus.DELIVERED || 
                       to == TrackingStatus.RETURNED_TO_SENDER;
            case DELIVERED:
                return false; // 已配送完成，不能再转换状态
            case EXCEPTION:
                return to == TrackingStatus.IN_TRANSIT || to == TrackingStatus.RETURNED_TO_SENDER;
            case RETURNED_TO_SENDER:
                return false; // 已退回，不能再转换状态
            default:
                return false;
        }
    }
    
    private void updateShippingOrderStatus(String trackingNumber, TrackingStatus trackingStatus) {
        ShippingOrder order = findOrderByTrackingNumber(trackingNumber);
        if (order == null) return;
        
        ShippingStatus newOrderStatus = mapTrackingStatusToShippingStatus(trackingStatus);
        if (newOrderStatus != null && newOrderStatus != order.getStatus()) {
            order.setStatus(newOrderStatus);
            order.setLastUpdated(LocalDateTime.now());
            saveShippingOrder(order);
        }
    }
    
    private ShippingOrder findOrderByTrackingNumber(String trackingNumber) {
        return shippingOrderDatabase.values().stream()
            .filter(order -> order.getShippingLabel() != null && 
                           order.getShippingLabel().getTrackingNumber().equals(trackingNumber))
            .findFirst()
            .orElse(null);
    }
    
    private ShippingStatus mapTrackingStatusToShippingStatus(TrackingStatus trackingStatus) {
        switch (trackingStatus) {
            case LABEL_CREATED:
            case PICKED_UP:
                return ShippingStatus.SHIPPED;
            case IN_TRANSIT:
            case OUT_FOR_DELIVERY:
                return ShippingStatus.IN_TRANSIT;
            case DELIVERED:
                return ShippingStatus.DELIVERED;
            case EXCEPTION:
                return ShippingStatus.EXCEPTION;
            case RETURNED_TO_SENDER:
                return ShippingStatus.RETURNED;
            default:
                return null;
        }
    }
    
    private void handleSpecialTrackingStatus(String trackingNumber, TrackingEvent event) {
        switch (event.getStatus()) {
            case DELIVERED:
                handleDeliveryCompletion(trackingNumber, event);
                break;
            case EXCEPTION:
                handleShippingException(trackingNumber, event);
                break;
            case DELIVERY_ATTEMPTED:
                handleDeliveryAttempt(trackingNumber, event);
                break;
            case RETURNED_TO_SENDER:
                handleReturnToSender(trackingNumber, event);
                break;
        }
    }
    
    private void handleDeliveryCompletion(String trackingNumber, TrackingEvent event) {
        ShippingOrder order = findOrderByTrackingNumber(trackingNumber);
        if (order != null) {
            order.setDeliveredAt(event.getTimestamp());
            order.setDeliveryConfirmation(event.getDescription());
            
            // 释放预留库存（如果有的话）
            releaseReservedInventory(order);
            
            // 更新承运商绩效
            updateCarrierPerformance(order.getCarrierId(), true);
            
            // 发送配送完成通知
            sendDeliveryCompletionNotification(order);
        }
    }
    
    private void handleShippingException(String trackingNumber, TrackingEvent event) {
        ShippingOrder order = findOrderByTrackingNumber(trackingNumber);
        if (order != null) {
            order.setExceptionReason(event.getDescription());
            
            // 根据异常类型采取不同措施
            String exceptionType = determineExceptionType(event.getDescription());
            handleExceptionByType(order, exceptionType);
            
            // 通知客服处理异常
            notifyCustomerServiceForException(order, event);
        }
    }
    
    private String determineExceptionType(String description) {
        if (description.toLowerCase().contains("address")) {
            return "ADDRESS_ISSUE";
        } else if (description.toLowerCase().contains("damaged")) {
            return "PACKAGE_DAMAGED";
        } else if (description.toLowerCase().contains("weather")) {
            return "WEATHER_DELAY";
        } else {
            return "OTHER";
        }
    }
    
    private void handleExceptionByType(ShippingOrder order, String exceptionType) {
        switch (exceptionType) {
            case "ADDRESS_ISSUE":
                // 联系客户确认地址
                requestAddressConfirmation(order);
                break;
            case "PACKAGE_DAMAGED":
                // 启动理赔流程
                initiateDamageClaimProcess(order);
                break;
            case "WEATHER_DELAY":
                // 更新预计配送时间
                updateEstimatedDelivery(order);
                break;
            default:
                // 通用异常处理
                escalateToManualHandling(order);
                break;
        }
    }
    
    private void handleDeliveryAttempt(String trackingNumber, TrackingEvent event) {
        ShippingOrder order = findOrderByTrackingNumber(trackingNumber);
        if (order != null) {
            order.setDeliveryAttempts(order.getDeliveryAttempts() + 1);
            
            // BUG INJECTION POINT 12: 配送尝试次数判断错误，应该是>=3次后返回发件人
            if (order.getDeliveryAttempts() < 3) {
                // 应该是 >= 3，但这里写成了 < 3，导致逻辑错误
                scheduleReturnToSender(order);
            } else {
                // 安排下次配送尝试
                scheduleNextDeliveryAttempt(order);
            }
        }
    }
    
    private void handleReturnToSender(String trackingNumber, TrackingEvent event) {
        ShippingOrder order = findOrderByTrackingNumber(trackingNumber);
        if (order != null) {
            order.setReturnedAt(event.getTimestamp());
            order.setReturnReason(event.getDescription());
            
            // 恢复库存
            restoreInventoryFromReturn(order);
            
            // 更新承运商绩效（配送失败）
            updateCarrierPerformance(order.getCarrierId(), false);
            
            // 通知客户和商家
            notifyReturnToSender(order);
        }
    }
    
    // 库存管理函数 (70+ functions)
    private boolean checkInventoryAvailability(Warehouse warehouse, List<ShippingItem> items) {
        for (ShippingItem item : items) {
            Integer available = warehouse.getInventory().get(item.getProductId());
            if (available == null || available < item.getQuantity()) {
                return false;
            }
        }
        return true;
    }
    
    private boolean reserveInventory(Warehouse warehouse, List<ShippingItem> items) {
        try {
            for (ShippingItem item : items) {
                Integer currentInventory = warehouse.getInventory().get(item.getProductId());
                if (currentInventory == null || currentInventory < item.getQuantity()) {
                    // 回滚之前的预留
                    rollbackInventoryReservation(warehouse, items, item);
                    return false;
                }
                
                warehouse.getInventory().put(item.getProductId(), 
                                           currentInventory - item.getQuantity());
                
                // 记录预留
                recordInventoryReservation(warehouse.getWarehouseId(), item.getProductId(), 
                                         item.getQuantity());
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }
    
    private void rollbackInventoryReservation(Warehouse warehouse, List<ShippingItem> items, 
                                            ShippingItem failedItem) {
        for (ShippingItem item : items) {
            if (item == failedItem) break; // 只回滚失败项之前的预留
            
            Integer currentInventory = warehouse.getInventory().get(item.getProductId());
            warehouse.getInventory().put(item.getProductId(), 
                                       currentInventory + item.getQuantity());
        }
    }
    
    private void recordInventoryReservation(String warehouseId, String productId, int quantity) {
        // 记录库存预留信息，用于后续释放
        System.out.println("Reserved inventory: " + quantity + " units of " + productId + 
                          " in warehouse " + warehouseId);
    }
    
    private void releaseInventory(Warehouse warehouse, List<ShippingItem> items) {
        for (ShippingItem item : items) {
            Integer currentInventory = warehouse.getInventory().get(item.getProductId());
            if (currentInventory != null) {
                warehouse.getInventory().put(item.getProductId(), 
                                           currentInventory + item.getQuantity());
            }
        }
    }
    
    private void releaseReservedInventory(ShippingOrder order) {
        // 配送完成后释放预留库存
        System.out.println("Releasing reserved inventory for order: " + order.getShippingOrderId());
    }
    
    private void restoreInventoryFromReturn(ShippingOrder order) {
        // 退货时恢复库存
        Warehouse warehouse = warehouseDatabase.get(order.getWarehouseId());
        if (warehouse != null) {
            for (ShippingItem item : order.getItems()) {
                Integer currentInventory = warehouse.getInventory().get(item.getProductId());
                if (currentInventory != null) {
                    warehouse.getInventory().put(item.getProductId(), 
                                               currentInventory + item.getQuantity());
                }
            }
        }
    }
    
    // 路线优化函数 (90+ functions)
    public List<DeliveryRoute> optimizeDeliveryRoutes(String warehouseId, LocalDate deliveryDate) {
        List<ShippingOrder> ordersToDeliver = getOrdersForDelivery(warehouseId, deliveryDate);
        if (ordersToDeliver.isEmpty()) {
            return new ArrayList<>();
        }
        
        // 按地理位置分组
        Map<String, List<ShippingOrder>> ordersByArea = groupOrdersByArea(ordersToDeliver);
        
        List<DeliveryRoute> optimizedRoutes = new ArrayList<>();
        
        for (Map.Entry<String, List<ShippingOrder>> entry : ordersByArea.entrySet()) {
            String area = entry.getKey();
            List<ShippingOrder> areaOrders = entry.getValue();
            
            // 为每个区域优化路线
            List<DeliveryRoute> areaRoutes = optimizeRoutesForArea(warehouseId, area, areaOrders);
            optimizedRoutes.addAll(areaRoutes);
        }
        
        return optimizedRoutes;
    }
    
    private List<ShippingOrder> getOrdersForDelivery(String warehouseId, LocalDate deliveryDate) {
        return shippingOrderDatabase.values().stream()
            .filter(order -> order.getWarehouseId().equals(warehouseId))
            .filter(order -> order.getStatus() == ShippingStatus.READY_FOR_DELIVERY)
            .filter(order -> order.getScheduledDeliveryDate().equals(deliveryDate))
            .collect(java.util.stream.Collectors.toList());
    }
    
    private Map<String, List<ShippingOrder>> groupOrdersByArea(List<ShippingOrder> orders) {
        Map<String, List<ShippingOrder>> groupedOrders = new HashMap<>();
        
        for (ShippingOrder order : orders) {
            String area = determineDeliveryArea(order.getShippingAddress());
            groupedOrders.computeIfAbsent(area, k -> new ArrayList<>()).add(order);
        }
        
        return groupedOrders;
    }
    
    private String determineDeliveryArea(ShippingAddress address) {
        // 根据邮编或地址确定配送区域
        String postalCode = address.getPostalCode();
        if (postalCode.startsWith("100")) return "AREA_A";
        if (postalCode.startsWith("200")) return "AREA_B";
        if (postalCode.startsWith("300")) return "AREA_C";
        return "AREA_OTHER";
    }
    
    private List<DeliveryRoute> optimizeRoutesForArea(String warehouseId, String area, 
                                                     List<ShippingOrder> orders) {
        List<DeliveryRoute> routes = new ArrayList<>();
        
        // 按配送车辆容量分组
        int maxOrdersPerRoute = 20; // 每条路线最多20个订单
        
        for (int i = 0; i < orders.size(); i += maxOrdersPerRoute) {
            int endIndex = Math.min(i + maxOrdersPerRoute, orders.size());
            List<ShippingOrder> routeOrders = orders.subList(i, endIndex);
            
            DeliveryRoute route = createOptimizedRoute(warehouseId, area, routeOrders);
            routes.add(route);
        }
        
        return routes;
    }
    
    private DeliveryRoute createOptimizedRoute(String warehouseId, String area, 
                                             List<ShippingOrder> orders) {
        DeliveryRoute route = new DeliveryRoute();
        route.setRouteId(generateRouteId());
        route.setWarehouseId(warehouseId);
        route.setDeliveryArea(area);
        route.setOrders(orders);
        route.setStatus(RouteStatus.PLANNED);
        route.setCreatedAt(LocalDateTime.now());
        
        // 计算最优配送顺序
        List<ShippingOrder> optimizedOrder = calculateOptimalDeliverySequence(orders);
        route.setOptimizedSequence(optimizedOrder);
        
        // 计算路线统计信息
        RouteStatistics stats = calculateRouteStatistics(optimizedOrder);
        route.setStatistics(stats);
        
        return route;
    }
    
    private String generateRouteId() {
        return "ROUTE_" + System.currentTimeMillis() + "_" + (int)(Math.random() * 1000);
    }
    
    private List<ShippingOrder> calculateOptimalDeliverySequence(List<ShippingOrder> orders) {
        // 使用简化的最近邻算法优化配送顺序
        List<ShippingOrder> optimized = new ArrayList<>();
        List<ShippingOrder> remaining = new ArrayList<>(orders);
        
        if (remaining.isEmpty()) return optimized;
        
        // 选择起始点（通常是距离仓库最近的订单）
        ShippingOrder current = remaining.remove(0);
        optimized.add(current);
        
        while (!remaining.isEmpty()) {
            ShippingOrder nearest = findNearestOrder(current, remaining);
            remaining.remove(nearest);
            optimized.add(nearest);
            current = nearest;
        }
        
        return optimized;
    }
    
    private ShippingOrder findNearestOrder(ShippingOrder current, List<ShippingOrder> candidates) {
        ShippingOrder nearest = null;
        double minDistance = Double.MAX_VALUE;
        
        for (ShippingOrder candidate : candidates) {
            double distance = calculateDistance(
                convertToAddress(current.getShippingAddress()),
                candidate.getShippingAddress()
            );
            
            if (distance < minDistance) {
                minDistance = distance;
                nearest = candidate;
            }
        }
        
        return nearest;
    }
    
    private Address convertToAddress(ShippingAddress shippingAddress) {
        Address address = new Address();
        address.setStreet(shippingAddress.getStreet());
        address.setCity(shippingAddress.getCity());
        address.setState(shippingAddress.getState());
        address.setPostalCode(shippingAddress.getPostalCode());
        address.setCountry(shippingAddress.getCountry());
        address.setLatitude(shippingAddress.getLatitude());
        address.setLongitude(shippingAddress.getLongitude());
        return address;
    }
    
    private RouteStatistics calculateRouteStatistics(List<ShippingOrder> orders) {
        RouteStatistics stats = new RouteStatistics();
        
        stats.setTotalOrders(orders.size());
        stats.setTotalWeight(calculateTotalWeight(orders));
        stats.setTotalVolume(calculateTotalVolume(orders));
        stats.setEstimatedDistance(calculateTotalDistance(orders));
        stats.setEstimatedDuration(calculateEstimatedDuration(orders));
        
        return stats;
    }
    
    private BigDecimal calculateTotalWeight(List<ShippingOrder> orders) {
        return orders.stream()
            .flatMap(order -> order.getItems().stream())
            .map(item -> item.getWeight().multiply(new BigDecimal(item.getQuantity())))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
    
    private BigDecimal calculateTotalVolume(List<ShippingOrder> orders) {
        BigDecimal totalVolume = BigDecimal.ZERO;
        
        for (ShippingOrder order : orders) {
            for (ShippingItem item : order.getItems()) {
                Dimensions dims = item.getDimensions();
                BigDecimal volume = dims.getLength().multiply(dims.getWidth()).multiply(dims.getHeight());
                totalVolume = totalVolume.add(volume.multiply(new BigDecimal(item.getQuantity())));
            }
        }
        
        return totalVolume;
    }
    
    private double calculateTotalDistance(List<ShippingOrder> orders) {
        if (orders.size() < 2) return 0.0;
        
        double totalDistance = 0.0;
        
        for (int i = 0; i < orders.size() - 1; i++) {
            ShippingAddress from = orders.get(i).getShippingAddress();
            ShippingAddress to = orders.get(i + 1).getShippingAddress();
            totalDistance += calculateDistance(convertToAddress(from), to);
        }
        
        return totalDistance;
    }
    
    private int calculateEstimatedDuration(List<ShippingOrder> orders) {
        // 估算配送时长（分钟）
        int baseTimePerOrder = 15; // 每个订单15分钟
        double totalDistance = calculateTotalDistance(orders);
        int travelTime = (int)(totalDistance * 2); // 每公里2分钟
        
        return orders.size() * baseTimePerOrder + travelTime;
    }
    
    // 辅助函数
    private ShippingOrder createShippingOrderEntity(ShippingRequest request, Warehouse warehouse, 
                                                   Carrier carrier, ShippingCost cost) {
        ShippingOrder order = new ShippingOrder();
        order.setShippingOrderId(generateShippingOrderId());
        order.setOrderId(request.getOrderId());
        order.setUserId(request.getUserId());
        order.setWarehouseId(warehouse.getWarehouseId());
        order.setCarrierId(carrier.getCarrierId());
        order.setShippingAddress(request.getShippingAddress());
        order.setItems(request.getItems());
        order.setShippingMethod(request.getShippingMethod());
        order.setShippingCost(cost);
        order.setStatus(ShippingStatus.CREATED);
        order.setCreatedAt(LocalDateTime.now());
        order.setLastUpdated(LocalDateTime.now());
        order.setDeliveryAttempts(0);
        order.setScheduledDeliveryDate(calculateScheduledDeliveryDate(request.getShippingMethod()));
        
        return order;
    }
    
    private String generateShippingOrderId() {
        return "SHIP_" + System.currentTimeMillis() + "_" + (int)(Math.random() * 10000);
    }
    
    private LocalDate calculateScheduledDeliveryDate(ShippingMethod method) {
        LocalDate today = LocalDate.now();
        
        switch (method) {
            case SAME_DAY:
                return today;
            case OVERNIGHT:
                return today.plusDays(1);
            case EXPRESS:
                return today.plusDays(2);
            case STANDARD:
                return today.plusDays(5);
            default:
                return today.plusDays(7);
        }
    }
    
    private ShippingLabel generateShippingLabel(ShippingOrder order) {
        ShippingLabel label = new ShippingLabel();
        label.setLabelId(generateLabelId());
        label.setTrackingNumber(generateTrackingNumber());
        label.setShippingOrderId(order.getShippingOrderId());
        label.setCarrierId(order.getCarrierId());
        label.setFromAddress(getWarehouseAddress(order.getWarehouseId()));
        label.setToAddress(order.getShippingAddress());
        label.setCreatedAt(LocalDateTime.now());
        label.setLabelFormat("PDF");
        label.setLabelData(generateLabelData(order));
        
        return label;
    }
    
    private String generateLabelId() {
        return "LABEL_" + System.currentTimeMillis() + "_" + (int)(Math.random() * 1000);
    }
    
    private String generateTrackingNumber() {
        return "TRK" + System.currentTimeMillis() + String.format("%04d", (int)(Math.random() * 10000));
    }
    
    private Address getWarehouseAddress(String warehouseId) {
        Warehouse warehouse = warehouseDatabase.get(warehouseId);
        return warehouse != null ? warehouse.getAddress() : null;
    }
    
    private String generateLabelData(ShippingOrder order) {
        // 生成标签数据（简化）
        return "LABEL_DATA_FOR_" + order.getShippingOrderId();
    }
    
    private void saveShippingOrder(ShippingOrder order) {
        shippingOrderDatabase.put(order.getShippingOrderId(), order);
    }
    
    private void initializeTracking(ShippingOrder order) {
        String trackingNumber = order.getShippingLabel().getTrackingNumber();
        List<TrackingEvent> events = new ArrayList<>();
        
        TrackingEvent initialEvent = new TrackingEvent();
        initialEvent.setEventId(generateEventId());
        initialEvent.setTrackingNumber(trackingNumber);
        initialEvent.setStatus(TrackingStatus.LABEL_CREATED);
        initialEvent.setDescription("Shipping label created");
        initialEvent.setTimestamp(LocalDateTime.now());
        initialEvent.setLocation("Warehouse");
        
        events.add(initialEvent);
        trackingDatabase.put(trackingNumber, events);
    }
    
    private String generateEventId() {
        return "EVENT_" + System.currentTimeMillis() + "_" + (int)(Math.random() * 1000);
    }
    
    private void notifyWarehouseForPacking(ShippingOrder order) {
        System.out.println("Notifying warehouse " + order.getWarehouseId() + 
                          " to pack order " + order.getShippingOrderId());
    }
    
    private void sendTrackingNotification(String trackingNumber, TrackingEvent event) {
        System.out.println("Sending tracking notification for " + trackingNumber + 
                          ": " + event.getStatus());
    }
    
    private void updateCarrierPerformance(String carrierId, boolean successful) {
        Carrier carrier = carrierDatabase.get(carrierId);
        if (carrier != null) {
            if (successful) {
                carrier.incrementSuccessfulDeliveries();
            } else {
                carrier.incrementFailedDeliveries();
            }
        }
    }
    
    private void sendDeliveryCompletionNotification(ShippingOrder order) {
        System.out.println("Delivery completed for order: " + order.getOrderId());
    }
    
    private void notifyCustomerServiceForException(ShippingOrder order, TrackingEvent event) {
        System.out.println("Exception reported for order " + order.getOrderId() + 
                          ": " + event.getDescription());
    }
    
    private void requestAddressConfirmation(ShippingOrder order) {
        System.out.println("Requesting address confirmation for order: " + order.getOrderId());
    }
    
    private void initiateDamageClaimProcess(ShippingOrder order) {
        System.out.println("Initiating damage claim process for order: " + order.getOrderId());
    }
    
    private void updateEstimatedDelivery(ShippingOrder order) {
        System.out.println("Updating estimated delivery for order: " + order.getOrderId());
    }
    
    private void escalateToManualHandling(ShippingOrder order) {
        System.out.println("Escalating order to manual handling: " + order.getOrderId());
    }
    
    private void scheduleReturnToSender(ShippingOrder order) {
        System.out.println("Scheduling return to sender for order: " + order.getOrderId());
    }
    
    private void scheduleNextDeliveryAttempt(ShippingOrder order) {
        System.out.println("Scheduling next delivery attempt for order: " + order.getOrderId());
    }
    
    private void notifyReturnToSender(ShippingOrder order) {
        System.out.println("Package returned to sender for order: " + order.getOrderId());
    }
}

// 支持类和枚举定义（由于篇幅限制，这里只列出主要的类定义）
class ShippingOrder {
    private String shippingOrderId;
    private String orderId;
    private String userId;
    private String warehouseId;
    private String carrierId;
    private ShippingAddress shippingAddress;
    private List<ShippingItem> items;
    private ShippingMethod shippingMethod;
    private ShippingCost shippingCost;
    private ShippingStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime lastUpdated;
    private LocalDate scheduledDeliveryDate;
    private LocalDateTime deliveredAt;
    private String deliveryConfirmation;
    private String exceptionReason;
    private int deliveryAttempts;
    private LocalDateTime returnedAt;
    private String returnReason;
    private ShippingLabel shippingLabel;
    
    // Getters and Setters (省略具体实现)
    public String getShippingOrderId() { return shippingOrderId; }
    public void setShippingOrderId(String shippingOrderId) { this.shippingOrderId = shippingOrderId; }
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String warehouseId) { this.warehouseId = warehouseId; }
    public String getCarrierId() { return carrierId; }
    public void setCarrierId(String carrierId) { this.carrierId = carrierId; }
    public ShippingAddress getShippingAddress() { return shippingAddress; }
    public void setShippingAddress(ShippingAddress shippingAddress) { this.shippingAddress = shippingAddress; }
    public List<ShippingItem> getItems() { return items; }
    public void setItems(List<ShippingItem> items) { this.items = items; }
    public ShippingMethod getShippingMethod() { return shippingMethod; }
    public void setShippingMethod(ShippingMethod shippingMethod) { this.shippingMethod = shippingMethod; }
    public ShippingCost getShippingCost() { return shippingCost; }
    public void setShippingCost(ShippingCost shippingCost) { this.shippingCost = shippingCost; }
    public ShippingStatus getStatus() { return status; }
    public void setStatus(ShippingStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getLastUpdated() { return lastUpdated; }
    public void setLastUpdated(LocalDateTime lastUpdated) { this.lastUpdated = lastUpdated; }
    public LocalDate getScheduledDeliveryDate() { return scheduledDeliveryDate; }
    public void setScheduledDeliveryDate(LocalDate scheduledDeliveryDate) { this.scheduledDeliveryDate = scheduledDeliveryDate; }
    public LocalDateTime getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(LocalDateTime deliveredAt) { this.deliveredAt = deliveredAt; }
    public String getDeliveryConfirmation() { return deliveryConfirmation; }
    public void setDeliveryConfirmation(String deliveryConfirmation) { this.deliveryConfirmation = deliveryConfirmation; }
    public String getExceptionReason() { return exceptionReason; }
    public void setExceptionReason(String exceptionReason) { this.exceptionReason = exceptionReason; }
    public int getDeliveryAttempts() { return deliveryAttempts; }
    public void setDeliveryAttempts(int deliveryAttempts) { this.deliveryAttempts = deliveryAttempts; }
    public LocalDateTime getReturnedAt() { return returnedAt; }
    public void setReturnedAt(LocalDateTime returnedAt) { this.returnedAt = returnedAt; }
    public String getReturnReason() { return returnReason; }
    public void setReturnReason(String returnReason) { this.returnReason = returnReason; }
    public ShippingLabel getShippingLabel() { return shippingLabel; }
    public void setShippingLabel(ShippingLabel shippingLabel) { this.shippingLabel = shippingLabel; }
}

// 其他支持类的定义（省略详细实现以节省空间）
class ShippingRequest {
    private String orderId;
    private String userId;
    private ShippingAddress shippingAddress;
    private List<ShippingItem> items;
    private ShippingMethod shippingMethod;
    
    // Getters and Setters
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public ShippingAddress getShippingAddress() { return shippingAddress; }
    public void setShippingAddress(ShippingAddress shippingAddress) { this.shippingAddress = shippingAddress; }
    public List<ShippingItem> getItems() { return items; }
    public void setItems(List<ShippingItem> items) { this.items = items; }
    public ShippingMethod getShippingMethod() { return shippingMethod; }
    public void setShippingMethod(ShippingMethod shippingMethod) { this.shippingMethod = shippingMethod; }
}

class ShippingAddress {
    private String recipientName;
    private String street;
    private String city;
    private String state;
    private String postalCode;
    private String country;
    private double latitude;
    private double longitude;
    
    // Getters and Setters
    public String getRecipientName() { return recipientName; }
    public void setRecipientName(String recipientName) { this.recipientName = recipientName; }
    public String getStreet() { return street; }
    public void setStreet(String street) { this.street = street; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getPostalCode() { return postalCode; }
    public void setPostalCode(String postalCode) { this.postalCode = postalCode; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }
    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }
}

class ShippingItem {
    private String productId;
    private int quantity;
    private BigDecimal weight;
    private Dimensions dimensions;
    private boolean dangerousGoodsApproved;
    
    // Getters and Setters
    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public BigDecimal getWeight() { return weight; }
    public void setWeight(BigDecimal weight) { this.weight = weight; }
    public Dimensions getDimensions() { return dimensions; }
    public void setDimensions(Dimensions dimensions) { this.dimensions = dimensions; }
    public boolean isDangerousGoodsApproved() { return dangerousGoodsApproved; }
    public void setDangerousGoodsApproved(boolean dangerousGoodsApproved) { this.dangerousGoodsApproved = dangerousGoodsApproved; }
}

class Dimensions {
    private BigDecimal length;
    private BigDecimal width;
    private BigDecimal height;
    
    // Getters and Setters
    public BigDecimal getLength() { return length; }
    public void setLength(BigDecimal length) { this.length = length; }
    public BigDecimal getWidth() { return width; }
    public void setWidth(BigDecimal width) { this.width = width; }
    public BigDecimal getHeight() { return height; }
    public void setHeight(BigDecimal height) { this.height = height; }
}

class Warehouse {
    private String warehouseId;
    private String name;
    private Address address;
    private WarehouseStatus status;
    private Map<String, Integer> inventory = new HashMap<>();
    private OperatingHours operatingHours;
    private int currentProcessingOrders;
    private int maxDailyCapacity;
    private double onTimeDeliveryRate;
    private double packingErrorRate;
    
    // Getters and Setters
    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String warehouseId) { this.warehouseId = warehouseId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Address getAddress() { return address; }
    public void setAddress(Address address) { this.address = address; }
    public WarehouseStatus getStatus() { return status; }
    public void setStatus(WarehouseStatus status) { this.status = status; }
    public Map<String, Integer> getInventory() { return inventory; }
    public void setInventory(Map<String, Integer> inventory) { this.inventory = inventory; }
    public OperatingHours getOperatingHours() { return operatingHours; }
    public void setOperatingHours(OperatingHours operatingHours) { this.operatingHours = operatingHours; }
    public int getCurrentProcessingOrders() { return currentProcessingOrders; }
    public void setCurrentProcessingOrders(int currentProcessingOrders) { this.currentProcessingOrders = currentProcessingOrders; }
    public int getMaxDailyCapacity() { return maxDailyCapacity; }
    public void setMaxDailyCapacity(int maxDailyCapacity) { this.maxDailyCapacity = maxDailyCapacity; }
    public double getOnTimeDeliveryRate() { return onTimeDeliveryRate; }
    public void setOnTimeDeliveryRate(double onTimeDeliveryRate) { this.onTimeDeliveryRate = onTimeDeliveryRate; }
    public double getPackingErrorRate() { return packingErrorRate; }
    public void setPackingErrorRate(double packingErrorRate) { this.packingErrorRate = packingErrorRate; }
}

class Address {
    private String street;
    private String city;
    private String state;
    private String postalCode;
    private String country;
    private double latitude;
    private double longitude;
    
    // Getters and Setters
    public String getStreet() { return street; }
    public void setStreet(String street) { this.street = street; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getPostalCode() { return postalCode; }
    public void setPostalCode(String postalCode) { this.postalCode = postalCode; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }
    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }
}

class OperatingHours {
    private int openHour;
    private int closeHour;
    
    public boolean isCurrentlyOpen() {
        int currentHour = LocalDateTime.now().getHour();
        return currentHour >= openHour && currentHour < closeHour;
    }
    
    // Getters and Setters
    public int getOpenHour() { return openHour; }
    public void setOpenHour(int openHour) { this.openHour = openHour; }
    public int getCloseHour() { return closeHour; }
    public void setCloseHour(int closeHour) { this.closeHour = closeHour; }
}

class Carrier {
    private String carrierId;
    private String name;
    private CarrierStatus status;
    private List<ShippingMethod> supportedMethods;
    private BigDecimal maxWeight;
    private Dimensions maxDimensions;
    private boolean handlesDangerousGoods;
    private double onTimeRate;
    private double serviceRating;
    private BigDecimal baseRate;
    private int baseDeliveryTime;
    private int successfulDeliveries;
    private int failedDeliveries;
    
    public boolean coversRoute(Address origin, ShippingAddress destination) {
        // 简化实现
        return true;
    }
    
    public boolean hasCapacity() {
        // 简化实现
        return true;
    }
    
    public void incrementSuccessfulDeliveries() {
        this.successfulDeliveries++;
    }
    
    public void incrementFailedDeliveries() {
        this.failedDeliveries++;
    }
    
    // Getters and Setters
    public String getCarrierId() { return carrierId; }
    public void setCarrierId(String carrierId) { this.carrierId = carrierId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public CarrierStatus getStatus() { return status; }
    public void setStatus(CarrierStatus status) { this.status = status; }
    public List<ShippingMethod> getSupportedMethods() { return supportedMethods; }
    public void setSupportedMethods(List<ShippingMethod> supportedMethods) { this.supportedMethods = supportedMethods; }
    public BigDecimal getMaxWeight() { return maxWeight; }
    public void setMaxWeight(BigDecimal maxWeight) { this.maxWeight = maxWeight; }
    public Dimensions getMaxDimensions() { return maxDimensions; }
    public void setMaxDimensions(Dimensions maxDimensions) { this.maxDimensions = maxDimensions; }
    public boolean handlesDangerousGoods() { return handlesDangerousGoods; }
    public void setHandlesDangerousGoods(boolean handlesDangerousGoods) { this.handlesDangerousGoods = handlesDangerousGoods; }
    public double getOnTimeRate() { return onTimeRate; }
    public void setOnTimeRate(double onTimeRate) { this.onTimeRate = onTimeRate; }
    public double getServiceRating() { return serviceRating; }
    public void setServiceRating(double serviceRating) { this.serviceRating = serviceRating; }
    public BigDecimal getBaseRate() { return baseRate; }
    public void setBaseRate(BigDecimal baseRate) { this.baseRate = baseRate; }
    public int getBaseDeliveryTime() { return baseDeliveryTime; }
    public void setBaseDeliveryTime(int baseDeliveryTime) { this.baseDeliveryTime = baseDeliveryTime; }
    public int getSuccessfulDeliveries() { return successfulDeliveries; }
    public void setSuccessfulDeliveries(int successfulDeliveries) { this.successfulDeliveries = successfulDeliveries; }
    public int getFailedDeliveries() { return failedDeliveries; }
    public void setFailedDeliveries(int failedDeliveries) { this.failedDeliveries = failedDeliveries; }
}

// 其他支持类（省略详细实现）
class ShippingCost {
    private BigDecimal baseCost;
    private BigDecimal weightCost;
    private BigDecimal dimensionCost;
    private BigDecimal distanceCost;
    private BigDecimal serviceCost;
    private BigDecimal additionalCost;
    private BigDecimal discount;
    private BigDecimal totalCost;
    
    // Getters and Setters
    public BigDecimal getBaseCost() { return baseCost; }
    public void setBaseCost(BigDecimal baseCost) { this.baseCost = baseCost; }
    public BigDecimal getWeightCost() { return weightCost; }
    public void setWeightCost(BigDecimal weightCost) { this.weightCost = weightCost; }
    public BigDecimal getDimensionCost() { return dimensionCost; }
    public void setDimensionCost(BigDecimal dimensionCost) { this.dimensionCost = dimensionCost; }
    public BigDecimal getDistanceCost() { return distanceCost; }
    public void setDistanceCost(BigDecimal distanceCost) { this.distanceCost = distanceCost; }
    public BigDecimal getServiceCost() { return serviceCost; }
    public void setServiceCost(BigDecimal serviceCost) { this.serviceCost = serviceCost; }
    public BigDecimal getAdditionalCost() { return additionalCost; }
    public void setAdditionalCost(BigDecimal additionalCost) { this.additionalCost = additionalCost; }
    public BigDecimal getDiscount() { return discount; }
    public void setDiscount(BigDecimal discount) { this.discount = discount; }
    public BigDecimal getTotalCost() { return totalCost; }
    public void setTotalCost(BigDecimal totalCost) { this.totalCost = totalCost; }
}

class ShippingLabel {
    private String labelId;
    private String trackingNumber;
    private String shippingOrderId;
    private String carrierId;
    private Address fromAddress;
    private ShippingAddress toAddress;
    private LocalDateTime createdAt;
    private String labelFormat;
    private String labelData;
    
    // Getters and Setters
    public String getLabelId() { return labelId; }
    public void setLabelId(String labelId) { this.labelId = labelId; }
    public String getTrackingNumber() { return trackingNumber; }
    public void setTrackingNumber(String trackingNumber) { this.trackingNumber = trackingNumber; }
    public String getShippingOrderId() { return shippingOrderId; }
    public void setShippingOrderId(String shippingOrderId) { this.shippingOrderId = shippingOrderId; }
    public String getCarrierId() { return carrierId; }
    public void setCarrierId(String carrierId) { this.carrierId = carrierId; }
    public Address getFromAddress() { return fromAddress; }
    public void setFromAddress(Address fromAddress) { this.fromAddress = fromAddress; }
    public ShippingAddress getToAddress() { return toAddress; }
    public void setToAddress(ShippingAddress toAddress) { this.toAddress = toAddress; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getLabelFormat() { return labelFormat; }
    public void setLabelFormat(String labelFormat) { this.labelFormat = labelFormat; }
    public String getLabelData() { return labelData; }
    public void setLabelData(String labelData) { this.labelData = labelData; }
}

class TrackingEvent {
    private String eventId;
    private String trackingNumber;
    private TrackingStatus status;
    private String description;
    private LocalDateTime timestamp;
    private String location;
    
    // Getters and Setters
    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public String getTrackingNumber() { return trackingNumber; }
    public void setTrackingNumber(String trackingNumber) { this.trackingNumber = trackingNumber; }
    public TrackingStatus getStatus() { return status; }
    public void setStatus(TrackingStatus status) { this.status = status; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
}

class TrackingInfo {
    private String trackingNumber;
    private List<TrackingEvent> events;
    private TrackingStatus currentStatus;
    private LocalDateTime estimatedDelivery;
    private LocalDateTime lastUpdate;
    
    // Getters and Setters
    public String getTrackingNumber() { return trackingNumber; }
    public void setTrackingNumber(String trackingNumber) { this.trackingNumber = trackingNumber; }
    public List<TrackingEvent> getEvents() { return events; }
    public void setEvents(List<TrackingEvent> events) { this.events = events; }
    public TrackingStatus getCurrentStatus() { return currentStatus; }
    public void setCurrentStatus(TrackingStatus currentStatus) { this.currentStatus = currentStatus; }
    public LocalDateTime getEstimatedDelivery() { return estimatedDelivery; }
    public void setEstimatedDelivery(LocalDateTime estimatedDelivery) { this.estimatedDelivery = estimatedDelivery; }
    public LocalDateTime getLastUpdate() { return lastUpdate; }
    public void setLastUpdate(LocalDateTime lastUpdate) { this.lastUpdate = lastUpdate; }
}

class DeliveryRoute {
    private String routeId;
    private String warehouseId;
    private String deliveryArea;
    private List<ShippingOrder> orders;
    private List<ShippingOrder> optimizedSequence;
    private RouteStatus status;
    private LocalDateTime createdAt;
    private RouteStatistics statistics;
    
    // Getters and Setters
    public String getRouteId() { return routeId; }
    public void setRouteId(String routeId) { this.routeId = routeId; }
    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String warehouseId) { this.warehouseId = warehouseId; }
    public String getDeliveryArea() { return deliveryArea; }
    public void setDeliveryArea(String deliveryArea) { this.deliveryArea = deliveryArea; }
    public List<ShippingOrder> getOrders() { return orders; }
    public void setOrders(List<ShippingOrder> orders) { this.orders = orders; }
    public List<ShippingOrder> getOptimizedSequence() { return optimizedSequence; }
    public void setOptimizedSequence(List<ShippingOrder> optimizedSequence) { this.optimizedSequence = optimizedSequence; }
    public RouteStatus getStatus() { return status; }
    public void setStatus(RouteStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public RouteStatistics getStatistics() { return statistics; }
    public void setStatistics(RouteStatistics statistics) { this.statistics = statistics; }
}

class RouteStatistics {
    private int totalOrders;
    private BigDecimal totalWeight;
    private BigDecimal totalVolume;
    private double estimatedDistance;
    private int estimatedDuration;
    
    // Getters and Setters
    public int getTotalOrders() { return totalOrders; }
    public void setTotalOrders(int totalOrders) { this.totalOrders = totalOrders; }
    public BigDecimal getTotalWeight() { return totalWeight; }
    public void setTotalWeight(BigDecimal totalWeight) { this.totalWeight = totalWeight; }
    public BigDecimal getTotalVolume() { return totalVolume; }
    public void setTotalVolume(BigDecimal totalVolume) { this.totalVolume = totalVolume; }
    public double getEstimatedDistance() { return estimatedDistance; }
    public void setEstimatedDistance(double estimatedDistance) { this.estimatedDistance = estimatedDistance; }
    public int getEstimatedDuration() { return estimatedDuration; }
    public void setEstimatedDuration(int estimatedDuration) { this.estimatedDuration = estimatedDuration; }
}

class ShippingRate {
    private BigDecimal rate;
    
    // Getters and Setters
    public BigDecimal getRate() { return rate; }
    public void setRate(BigDecimal rate) { this.rate = rate; }
}

class ShippingResult {
    private boolean success;
    private String message;
    private String shippingOrderId;
    private String trackingNumber;
    
    public static ShippingResult success(String shippingOrderId, String trackingNumber) {
        ShippingResult result = new ShippingResult();
        result.success = true;
        result.shippingOrderId = shippingOrderId;
        result.trackingNumber = trackingNumber;
        return result;
    }
    
    public static ShippingResult failure(String message) {
        ShippingResult result = new ShippingResult();
        result.success = false;
        result.message = message;
        return result;
    }
    
    // Getters and Setters
    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getShippingOrderId() { return shippingOrderId; }
    public void setShippingOrderId(String shippingOrderId) { this.shippingOrderId = shippingOrderId; }
    public String getTrackingNumber() { return trackingNumber; }
    public void setTrackingNumber(String trackingNumber) { this.trackingNumber = trackingNumber; }
}

// 枚举类型
enum ShippingStatus {
    CREATED, CONFIRMED, SHIPPED, IN_TRANSIT, OUT_FOR_DELIVERY, DELIVERED, EXCEPTION, RETURNED, CANCELLED, READY_FOR_DELIVERY
}

enum ShippingMethod {
    STANDARD, EXPRESS, OVERNIGHT, SAME_DAY, SIGNATURE_REQUIRED, INSURANCE
}

enum WarehouseStatus {
    ACTIVE, INACTIVE, MAINTENANCE
}

enum CarrierStatus {
    ACTIVE, INACTIVE, SUSPENDED
}

enum TrackingStatus {
    LABEL_CREATED, PICKED_UP, IN_TRANSIT, OUT_FOR_DELIVERY, DELIVERED, DELIVERY_ATTEMPTED, EXCEPTION, RETURNED_TO_SENDER, UNKNOWN
}

enum RouteStatus {
    PLANNED, IN_PROGRESS, COMPLETED, CANCELLED
}