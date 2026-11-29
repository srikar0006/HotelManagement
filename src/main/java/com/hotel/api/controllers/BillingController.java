package com.hotel.api.controllers;

import com.hotel.api.StaffGuard;
import com.hotel.api.auth.AuthInterceptor;
import com.hotel.api.dto.FolioDto;
import com.hotel.api.dto.InvoiceDto;
import com.hotel.api.dto.PaymentRequest;
import com.hotel.api.dto.ServiceOrderDto;
import com.hotel.api.dto.ServiceOrderRequest;
import com.hotel.api.dto.ServiceTypeDto;
import com.hotel.billing.BillingService;
import com.hotel.billing.IdempotencyKey;
import com.hotel.billing.PaymentFailedException;
import com.hotel.billing.PaymentResult;
import com.hotel.booking.BookingId;
import com.hotel.common.NotFoundException;
import com.hotel.services.ServiceOrderService;
import com.hotel.services.ServiceType;
import com.hotel.staff.Role;
import com.hotel.staff.Staff;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;

/**
 * Bills: the folio, payments (idempotent), extra services and the final invoice.
 */
@RestController
@RequestMapping("/api")
public class BillingController {

    private final BillingService billing;
    private final ServiceOrderService serviceOrders;
    private final StaffGuard guard;

    public BillingController(BillingService billing, ServiceOrderService serviceOrders, StaffGuard guard) {
        this.billing = billing;
        this.serviceOrders = serviceOrders;
        this.guard = guard;
    }

    @GetMapping("/bookings/{id}/folio")
    public FolioDto folio(@RequestAttribute(AuthInterceptor.STAFF) Staff staff, @PathVariable String id) {
        guard.require(staff, Role.Permission.VIEW_BOOKINGS, "view bill");
        return FolioDto.from(billing.folio(BookingId.of(id)));
    }

    /** Pays (part of) the balance. The same Idempotency-Key never charges twice. */
    @PostMapping("/bookings/{id}/payments")
    public FolioDto pay(@RequestAttribute(AuthInterceptor.STAFF) Staff staff, @PathVariable String id,
                        @RequestHeader("Idempotency-Key") String idempotencyKey, @RequestBody PaymentRequest body) {
        guard.require(staff, Role.Permission.TAKE_PAYMENT, "take payment");
        BookingId bookingId = BookingId.of(id);
        PaymentResult result = billing.pay(bookingId, body.toSplit(), IdempotencyKey.of(idempotencyKey));
        if (!result.isSuccess()) {
            throw new PaymentFailedException("Payment failed: " + result.describe());
        }
        return FolioDto.from(billing.folio(bookingId));
    }

    @PostMapping("/bookings/{id}/services")
    public ServiceOrderDto orderService(@RequestAttribute(AuthInterceptor.STAFF) Staff staff, @PathVariable String id,
                                        @RequestBody ServiceOrderRequest body) {
        guard.require(staff, Role.Permission.ADD_SERVICE, "order service");
        return ServiceOrderDto.from(serviceOrders.order(BookingId.of(id), body.requiredType(), body.quantityOrOne()));
    }

    @GetMapping("/bookings/{id}/services")
    public List<ServiceOrderDto> services(@RequestAttribute(AuthInterceptor.STAFF) Staff staff, @PathVariable String id) {
        guard.require(staff, Role.Permission.VIEW_BOOKINGS, "view services");
        return serviceOrders.ordersFor(BookingId.of(id)).stream().map(ServiceOrderDto::from).toList();
    }

    @GetMapping("/bookings/{id}/invoice")
    public InvoiceDto invoice(@RequestAttribute(AuthInterceptor.STAFF) Staff staff, @PathVariable String id) {
        guard.require(staff, Role.Permission.VIEW_BOOKINGS, "view invoice");
        return billing.invoice(BookingId.of(id)).map(InvoiceDto::from)
                .orElseThrow(() -> new NotFoundException("Booking " + id + " has no invoice yet (it is issued at check-out)"));
    }

    @GetMapping("/service-types")
    public List<ServiceTypeDto> serviceTypes() {
        return Arrays.stream(ServiceType.values()).map(ServiceTypeDto::from).toList();
    }
}
