package com.restauranthub.order;

import com.restauranthub.food.Food;
import com.restauranthub.food.FoodRepository;
import com.restauranthub.food.exception.FoodNotFoundException;
import com.restauranthub.order.dto.CreateOrderRequest;
import com.restauranthub.order.dto.OrderDeliveryRequest;
import com.restauranthub.order.dto.OrderItemRequest;
import com.restauranthub.order.dto.OrderResponse;
import com.restauranthub.order.dto.OrderStatusHistoryResponse;
import com.restauranthub.order.dto.ReorderItemDto;
import com.restauranthub.order.dto.ReorderPreviewResponse;
import com.restauranthub.order.dto.ReorderUnavailableItemDto;
import com.restauranthub.order.exception.FoodUnavailableException;
import com.restauranthub.order.exception.OrderCancellationNotAllowedException;
import com.restauranthub.order.exception.OrderNotFoundException;
import com.restauranthub.order.exception.OrdersClosedException;
import com.restauranthub.settings.RestaurantSettings;
import com.restauranthub.settings.RestaurantSettingsService;
import com.restauranthub.user.User;
import com.restauranthub.user.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Enterprise Service governing customer order processing and lifecycle management.
 *
 * Security & Financial Guarantees:
 * 1. Server-Authoritative Pricing: Disregards any client-supplied totals/prices.
 *    Current prices are loaded directly from MySQL, and totals are computed with BigDecimal.
 * 2. Dynamic Restaurant Policy: Delivery fee, free delivery threshold, and ordering status
 *    are driven dynamically by active RestaurantSettings.
 * 3. Atomic Transaction Management: Order creation and item snapshot saves occur in a single transaction.
 * 4. Customer Ownership Isolation: Users can only query orders associated with their authenticated ID.
 */
@Service
public class OrderService {

    public static final BigDecimal DEFAULT_FREE_DELIVERY_THRESHOLD = new BigDecimal("500.00");
    public static final BigDecimal DEFAULT_STANDARD_DELIVERY_FEE = new BigDecimal("40.00");
    public static final int DEFAULT_ESTIMATED_DELIVERY_MINUTES = 35;

    private final OrderRepository orderRepository;
    private final FoodRepository foodRepository;
    private final UserRepository userRepository;
    private final RestaurantSettingsService settingsService;
    private final OrderStatusManager orderStatusManager;
    private final com.restauranthub.serviceability.RestaurantAvailabilityService availabilityService;
    private final java.time.Clock clock;

    @org.springframework.beans.factory.annotation.Autowired
    public OrderService(
            OrderRepository orderRepository,
            FoodRepository foodRepository,
            UserRepository userRepository,
            RestaurantSettingsService settingsService,
            OrderStatusManager orderStatusManager,
            com.restauranthub.serviceability.RestaurantAvailabilityService availabilityService,
            java.time.Clock clock
    ) {
        this.orderRepository = orderRepository;
        this.foodRepository = foodRepository;
        this.userRepository = userRepository;
        this.settingsService = settingsService;
        this.orderStatusManager = orderStatusManager;
        this.availabilityService = availabilityService;
        this.clock = clock;
    }

    public OrderService(
            OrderRepository orderRepository,
            FoodRepository foodRepository,
            UserRepository userRepository,
            RestaurantSettingsService settingsService,
            OrderStatusManager orderStatusManager,
            com.restauranthub.serviceability.RestaurantAvailabilityService availabilityService
    ) {
        this(orderRepository, foodRepository, userRepository, settingsService, orderStatusManager, availabilityService, java.time.Clock.systemDefaultZone());
    }

    public OrderService(
            OrderRepository orderRepository,
            FoodRepository foodRepository,
            UserRepository userRepository,
            RestaurantSettingsService settingsService,
            OrderStatusManager orderStatusManager
    ) {
        this(orderRepository, foodRepository, userRepository, settingsService, orderStatusManager, null, java.time.Clock.systemDefaultZone());
    }

    private static final java.security.SecureRandom SECURE_RANDOM = new java.security.SecureRandom();
    private static final String ORDER_NUMBER_CHARS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";

    /**
     * Creates a new customer order with server-calculated financial totals and snapshots.
     *
     * @param request   validated order creation payload containing items and delivery info
     * @param userEmail email of the currently authenticated principal
     * @return safe OrderResponse
     */
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request, String userEmail) {
        User user = resolveAuthenticatedUser(userEmail);

        RestaurantSettings settings = settingsService.getActiveSettings();
        if (Boolean.FALSE.equals(settings.getAcceptingOrders())) {
            throw new OrdersClosedException();
        }

        if (request.items() == null || request.items().isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one item.");
        }

        OrderDeliveryRequest delivery = request.delivery();
        if (delivery == null) {
            throw new IllegalArgumentException("Delivery details are required.");
        }

        PaymentMethod paymentMethod = request.paymentMethod();
        if (paymentMethod == null) {
            throw new IllegalArgumentException("Payment method is required.");
        }
        if (paymentMethod != PaymentMethod.COD) {
            throw new com.restauranthub.order.exception.UnsupportedPaymentMethodException(
                    "Online payment is not available yet. Please choose Cash on Delivery."
            );
        }

        BigDecimal subtotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        Order order = new Order();
        order.setOrderNumber(generateUniqueOrderNumber());
        order.setUser(user);
        order.setStatus(OrderStatus.CONFIRMED);
        order.setPaymentMethod(paymentMethod);

        // Immutable delivery snapshot
        order.setRecipientName(delivery.recipientName());
        order.setRecipientPhone(delivery.phone());
        order.setAddressLine1(delivery.addressLine1());
        order.setAddressLine2(delivery.addressLine2());
        order.setLandmark(delivery.landmark());
        order.setCity(delivery.city());
        order.setState(delivery.state());
        order.setPincode(delivery.pincode());
        order.setDeliveryInstructions(delivery.deliveryInstructions());

        // Legacy columns populated for backward compatibility with older database viewers
        order.setCustomerName(user.getFullName());
        order.setCustomerEmail(user.getEmail());
        order.setCustomerPhone(user.getPhone() != null ? user.getPhone() : delivery.phone());
        order.setPostalCode(delivery.pincode());

        int estimatedDeliveryMinutes = settings.getEstimatedDeliveryMinutes() != null
                ? settings.getEstimatedDeliveryMinutes()
                : DEFAULT_ESTIMATED_DELIVERY_MINUTES;
        order.setEstimatedDeliveryMinutes(estimatedDeliveryMinutes);

        for (OrderItemRequest itemReq : request.items()) {
            if (itemReq.quantity() == null || itemReq.quantity() <= 0) {
                throw new IllegalArgumentException("Item quantity must be at least 1.");
            }

            Food food = foodRepository.findById(itemReq.foodId())
                    .orElseThrow(() -> new FoodNotFoundException(itemReq.foodId()));

            if (!Boolean.TRUE.equals(food.getAvailable())
                    || food.getCategory() == null
                    || !Boolean.TRUE.equals(food.getCategory().getActive())) {
                throw new FoodUnavailableException(food.getId(), food.getName());
            }

            BigDecimal unitPrice = food.getPrice().setScale(2, RoundingMode.HALF_UP);
            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(itemReq.quantity()))
                    .setScale(2, RoundingMode.HALF_UP);

            subtotal = subtotal.add(lineTotal);

            OrderItem orderItem = new OrderItem(
                    order,
                    food,
                    food.getName(),
                    unitPrice,
                    itemReq.quantity(),
                    lineTotal
            );

            order.addItem(orderItem);
        }

        if (availabilityService != null) {
            availabilityService.validateOrderPlacement(delivery.pincode(), subtotal);
        }

        BigDecimal deliveryFee = calculateDeliveryFee(subtotal, settings);
        BigDecimal total = subtotal.add(deliveryFee).setScale(2, RoundingMode.HALF_UP);

        order.setSubtotal(subtotal);
        order.setDeliveryFee(deliveryFee);
        order.setTotal(total);

        LocalDateTime now = LocalDateTime.now(clock != null ? clock : java.time.Clock.systemDefaultZone());
        order.setConfirmedAt(now);
        OrderStatusHistory initialHistory = new OrderStatusHistory(
                order,
                null,
                OrderStatus.CONFIRMED,
                user,
                "CUSTOMER",
                "Order placed successfully"
        );
        order.addStatusHistory(initialHistory);

        Order savedOrder = orderRepository.save(order);
        return OrderResponse.fromEntity(savedOrder);
    }

    /**
     * Cancels an order belonging to the authenticated customer.
     * Allowed only when the order is in CONFIRMED status and requires a valid non-blank reason.
     *
     * @param orderId   order primary key
     * @param reason    customer-provided cancellation reason
     * @param userEmail email of the authenticated customer
     * @return updated OrderResponse
     */
    @Transactional
    public OrderResponse cancelOrder(Long orderId, String reason, String userEmail) {
        if (reason == null || reason.trim().length() < 3) {
            throw new IllegalArgumentException("Cancellation reason must be at least 3 characters.");
        }
        if (reason.trim().length() > 500) {
            throw new IllegalArgumentException("Cancellation reason cannot exceed 500 characters.");
        }
        String trimmedReason = reason.trim();

        User user = resolveAuthenticatedUser(userEmail);
        Order order = orderRepository.findByIdAndUserId(orderId, user.getId())
                .orElseThrow(() -> new OrderNotFoundException(orderId));

        OrderStatus currentStatus = order.getStatus();
        if (currentStatus == OrderStatus.PREPARING) {
            throw new OrderCancellationNotAllowedException("This order can no longer be cancelled because preparation has started.");
        }
        if (!orderStatusManager.canCustomerCancel(currentStatus)) {
            throw new OrderCancellationNotAllowedException(
                    String.format("Cannot cancel order in '%s' status.", currentStatus)
            );
        }

        LocalDateTime now = LocalDateTime.now(clock != null ? clock : java.time.Clock.systemDefaultZone());
        order.setStatus(OrderStatus.CANCELLED);
        order.setCancellationReason(trimmedReason);
        order.setCancelledAt(now);
        order.setCancelledByUser(user);
        order.setCancelledByRole("CUSTOMER");

        OrderStatusHistory history = new OrderStatusHistory(
                order,
                currentStatus,
                OrderStatus.CANCELLED,
                user,
                "CUSTOMER",
                trimmedReason
        );
        order.addStatusHistory(history);

        Order savedOrder = orderRepository.save(order);
        return OrderResponse.fromEntity(savedOrder);
    }

    /**
     * Retrieves the status audit trail for a customer-owned order.
     *
     * @param orderId   order primary key
     * @param userEmail email of the authenticated customer
     * @return list of status history entries
     */
    @Transactional(readOnly = true)
    public List<OrderStatusHistoryResponse> getOrderStatusHistory(Long orderId, String userEmail) {
        User user = resolveAuthenticatedUser(userEmail);
        Order order = orderRepository.findByIdAndUserId(orderId, user.getId())
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        return order.getStatusHistory().stream()
                .map(OrderStatusHistoryResponse::fromEntity)
                .toList();
    }

    /**
     * Retrieves the order history for the authenticated customer, ordered newest first.
     *
     * @param userEmail email of the currently authenticated principal
     * @return list of orders belonging to the customer
     */
    @Transactional(readOnly = true)
    public List<OrderResponse> getCustomerOrders(String userEmail) {
        User user = resolveAuthenticatedUser(userEmail);
        List<Order> orders = orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        return orders.stream().map(OrderResponse::fromEntity).toList();
    }

    /**
     * Retrieves a single order by ID belonging specifically to the authenticated customer.
     *
     * @param orderId   order primary key
     * @param userEmail email of the currently authenticated principal
     * @return OrderResponse if owned by the customer
     */
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long orderId, String userEmail) {
        User user = resolveAuthenticatedUser(userEmail);
        Order order = orderRepository.findByIdAndUserId(orderId, user.getId())
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        return OrderResponse.fromEntity(order);
    }

    /**
     * Evaluates a customer's past order against the live restaurant catalog for reordering.
     * Evaluates current food existence, current availability, category active status,
     * and current live prices. Historical prices are never used.
     *
     * @param orderId   order primary key
     * @param userEmail email of the authenticated customer
     * @return ReorderPreviewResponse containing available items with live prices and unavailable items
     */
    @Transactional(readOnly = true)
    public ReorderPreviewResponse getReorderPreview(Long orderId, String userEmail) {
        User user = resolveAuthenticatedUser(userEmail);
        Order order = orderRepository.findByIdAndUserId(orderId, user.getId())
                .orElseThrow(() -> new OrderNotFoundException(orderId));

        List<ReorderItemDto> availableItems = new java.util.ArrayList<>();
        List<ReorderUnavailableItemDto> unavailableItems = new java.util.ArrayList<>();

        if (order.getItems() != null) {
            for (OrderItem item : order.getItems()) {
                Long foodId = item.getFood() != null ? item.getFood().getId() : null;
                if (foodId == null) {
                    unavailableItems.add(new ReorderUnavailableItemDto(
                            null,
                            item.getFoodName(),
                            item.getQuantity(),
                            "Item is no longer available on the menu"
                    ));
                    continue;
                }

                java.util.Optional<Food> foodOpt = foodRepository.findById(foodId);
                if (foodOpt.isEmpty()) {
                    unavailableItems.add(new ReorderUnavailableItemDto(
                            foodId,
                            item.getFoodName(),
                            item.getQuantity(),
                            "Item is no longer available on the menu"
                    ));
                    continue;
                }

                Food food = foodOpt.get();
                if (!Boolean.TRUE.equals(food.getAvailable())) {
                    unavailableItems.add(new ReorderUnavailableItemDto(
                            foodId,
                            food.getName(),
                            item.getQuantity(),
                            "Item is currently out of stock"
                    ));
                    continue;
                }

                if (food.getCategory() == null || !Boolean.TRUE.equals(food.getCategory().getActive())) {
                    unavailableItems.add(new ReorderUnavailableItemDto(
                            foodId,
                            food.getName(),
                            item.getQuantity(),
                            "Item's category is currently inactive"
                    ));
                    continue;
                }

                // Available: Authoritative current price from database
                BigDecimal currentPrice = food.getPrice().setScale(2, RoundingMode.HALF_UP);
                availableItems.add(new ReorderItemDto(
                        food.getId(),
                        food.getName(),
                        item.getQuantity(),
                        currentPrice,
                        true,
                        food.getImage(),
                        food.getVeg(),
                        food.getCategory().getName()
                ));
            }
        }

        boolean canReorder = !availableItems.isEmpty();
        return new ReorderPreviewResponse(
                order.getId(),
                order.getOrderNumber(),
                availableItems,
                unavailableItems,
                canReorder
        );
    }

    /**
     * Calculates the delivery fee based on active RestaurantSettings.
     * Rule: Free delivery if subtotal >= freeDeliveryThreshold, otherwise deliveryFee.
     *
     * @param subtotal calculated items subtotal
     * @param settings active restaurant configuration
     * @return delivery fee as BigDecimal
     */
    public BigDecimal calculateDeliveryFee(BigDecimal subtotal, RestaurantSettings settings) {
        if (subtotal == null || subtotal.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal threshold = settings != null && settings.getFreeDeliveryThreshold() != null
                ? settings.getFreeDeliveryThreshold()
                : DEFAULT_FREE_DELIVERY_THRESHOLD;

        BigDecimal fee = settings != null && settings.getDeliveryFee() != null
                ? settings.getDeliveryFee()
                : DEFAULT_STANDARD_DELIVERY_FEE;

        if (subtotal.compareTo(threshold) >= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return fee.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Overload for delivery fee calculation using current active settings.
     *
     * @param subtotal calculated items subtotal
     * @return delivery fee as BigDecimal
     */
    public BigDecimal calculateDeliveryFee(BigDecimal subtotal) {
        RestaurantSettings settings = settingsService != null ? settingsService.getActiveSettings() : null;
        return calculateDeliveryFee(subtotal, settings);
    }

    public String generateUniqueOrderNumber() {
        String datePart = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE);
        String orderNumber;
        int attempts = 0;
        do {
            StringBuilder sb = new StringBuilder(10);
            for (int i = 0; i < 10; i++) {
                int index = SECURE_RANDOM.nextInt(ORDER_NUMBER_CHARS.length());
                sb.append(ORDER_NUMBER_CHARS.charAt(index));
            }
            orderNumber = "RH-" + datePart + "-" + sb.toString();
            attempts++;
            if (attempts > 20) {
                throw new IllegalStateException("Failed to generate a unique order number after multiple attempts.");
            }
        } while (orderRepository.existsByOrderNumber(orderNumber));
        return orderNumber;
    }

    private User resolveAuthenticatedUser(String userEmail) {
        if (userEmail == null || userEmail.isBlank()) {
            throw new BadCredentialsException("User is not authenticated.");
        }
        return userRepository.findByEmailIgnoreCase(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new BadCredentialsException("Authenticated user not found in database."));
    }
}

