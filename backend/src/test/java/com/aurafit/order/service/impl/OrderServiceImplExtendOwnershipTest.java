package com.aurafit.order.service.impl;

import com.aurafit.business.cart.repository.CartItemRepository;
import com.aurafit.business.cart.repository.CartRepository;
import com.aurafit.business.catalog.entity.Costume;
import com.aurafit.business.catalog.entity.CostumeItem;
import com.aurafit.business.catalog.repository.CostumeItemRepository;
import com.aurafit.business.catalog.service.EventPricingService;
import com.aurafit.business.interaction.service.InteractionEventRecorderService;
import com.aurafit.business.order.dto.response.OrderResponse;
import com.aurafit.business.order.entity.RentalOrder;
import com.aurafit.business.order.entity.RentalOrderDetail;
import com.aurafit.business.order.enums.OrderStatus;
import com.aurafit.business.order.enums.ReturnStatus;
import com.aurafit.business.order.repository.HandoverRecordRepository;
import com.aurafit.business.order.repository.PromotionRepository;
import com.aurafit.business.order.repository.RentalOrderDetailRepository;
import com.aurafit.business.order.repository.RentalOrderRepository;
import com.aurafit.business.order.service.impl.OrderServiceImpl;
import com.aurafit.business.order.service.impl.PricingEngineService;
import com.aurafit.business.payment.repository.PaymentRepository;
import com.aurafit.business.shipping.service.GhnIntegrationService;
import com.aurafit.business.user.entity.User;
import com.aurafit.business.user.repository.UserRepository;
import com.aurafit.common.exception.BadRequestException;
import com.aurafit.common.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * R-16: a customer can only extend their own rental order.
 */
@ExtendWith(MockitoExtension.class)
class OrderServiceImplExtendOwnershipTest {

    private static final long OWNER_ID = 1L;
    private static final long OTHER_CUSTOMER_ID = 2L;
    private static final long ORDER_ID = 10L;

    @Mock private RentalOrderRepository rentalOrderRepository;
    @Mock private CartRepository cartRepository;
    @Mock private CartItemRepository cartItemRepository;
    @Mock private CostumeItemRepository costumeItemRepository;
    @Mock private UserRepository userRepository;
    @Mock private InteractionEventRecorderService interactionEventRecorderService;
    @Mock private HandoverRecordRepository handoverRecordRepository;
    @Mock private RentalOrderDetailRepository rentalOrderDetailRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private EventPricingService eventPricingService;
    @Mock private GhnIntegrationService ghnIntegrationService;
    @Mock private PromotionRepository promotionRepository;

    private OrderServiceImpl orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderServiceImpl(
                rentalOrderRepository,
                cartRepository,
                cartItemRepository,
                costumeItemRepository,
                userRepository,
                interactionEventRecorderService,
                handoverRecordRepository,
                rentalOrderDetailRepository,
                paymentRepository,
                new PricingEngineService(),
                eventPricingService,
                ghnIntegrationService,
                promotionRepository
        );
    }

    @Test
    void anotherCustomerCannotExtendTheOrder() {
        LocalDate currentEnd = LocalDate.now().plusDays(2);
        RentalOrder order = rentedOrderOwnedBy(OWNER_ID, currentEnd);
        when(rentalOrderRepository.findByIdWithDetailsAndCostumes(ORDER_ID)).thenReturn(Optional.of(order));

        assertThrows(ResourceNotFoundException.class,
                () -> orderService.extendRentalOrder(ORDER_ID, OTHER_CUSTOMER_ID, currentEnd.plusDays(3)));

        verify(rentalOrderRepository, never()).save(any());
        verifyNoInteractions(rentalOrderDetailRepository);
        assertEquals(currentEnd, order.getDetails().get(0).getRentalEndDate());
    }

    @Test
    void theOwnerCanStillExtendTheOrder() {
        LocalDate currentEnd = LocalDate.now().plusDays(2);
        LocalDate newEnd = currentEnd.plusDays(3);
        RentalOrder order = rentedOrderOwnedBy(OWNER_ID, currentEnd);
        when(rentalOrderRepository.findByIdWithDetailsAndCostumes(ORDER_ID)).thenReturn(Optional.of(order));
        when(rentalOrderDetailRepository.existsOverlappingBookingForCostumeItem(20L, ORDER_ID, currentEnd, newEnd.plusDays(2)))
                .thenReturn(false);
        when(rentalOrderRepository.save(order)).thenReturn(order);

        OrderResponse response = orderService.extendRentalOrder(ORDER_ID, OWNER_ID, newEnd);

        assertEquals(ORDER_ID, response.id());
        assertEquals(newEnd, order.getDetails().get(0).getRentalEndDate());
        assertEquals(new BigDecimal("300000"), order.getExtensionFee());
        verify(rentalOrderRepository).save(order);
    }

    @Test
    void ownerCannotShortenOrKeepSameEndDate() {
        LocalDate currentEnd = LocalDate.now().plusDays(4);
        RentalOrder order = rentedOrderOwnedBy(OWNER_ID, currentEnd);
        when(rentalOrderRepository.findByIdWithDetailsAndCostumes(ORDER_ID)).thenReturn(Optional.of(order));

        assertThrows(BadRequestException.class,
                () -> orderService.extendRentalOrder(ORDER_ID, OWNER_ID, currentEnd.minusDays(1)));
        assertThrows(BadRequestException.class,
                () -> orderService.extendRentalOrder(ORDER_ID, OWNER_ID, currentEnd));

        verify(rentalOrderRepository, never()).save(any());
        assertEquals(currentEnd, order.getRentalEndDate());
    }

    private static RentalOrder rentedOrderOwnedBy(long ownerId, LocalDate currentEnd) {
        User owner = new User();
        owner.setId(ownerId);

        Costume costume = Costume.builder()
                .id(5L)
                .name("Áo dài đỏ")
                .rentalPrice(new BigDecimal("100000"))
                .depositPrice(new BigDecimal("500000"))
                .build();
        CostumeItem item = CostumeItem.builder()
                .id(20L)
                .sku("AF-AD-01")
                .size("M")
                .color("Đỏ")
                .costume(costume)
                .build();
        RentalOrderDetail detail = RentalOrderDetail.builder()
                .id(30L)
                .costumeItem(item)
                .pricePerDay(new BigDecimal("100000"))
                .rentalDays(2)
                .rentalStartDate(currentEnd.minusDays(2))
                .rentalEndDate(currentEnd)
                .subtotal(new BigDecimal("200000"))
                .deposit(new BigDecimal("500000"))
                .price(new BigDecimal("700000"))
                .returnStatus(ReturnStatus.NOT_RETURNED)
                .build();

        List<RentalOrderDetail> details = new ArrayList<>();
        details.add(detail);
        return RentalOrder.builder()
                .id(ORDER_ID)
                .user(owner)
                .status(OrderStatus.RENTED)
                .receiverName("Khách AuraFit")
                .receiverPhone("0900000000")
                .deliveryAddress("12 Lê Lợi, Quận 1")
                .totalRentalPrice(new BigDecimal("200000"))
                .totalDeposit(new BigDecimal("500000"))
                .totalPrice(new BigDecimal("700000"))
                .rentalStartDate(currentEnd.minusDays(2))
                .rentalEndDate(currentEnd)
                .details(details)
                .build();
    }
}
