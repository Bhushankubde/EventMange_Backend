package com.event.EventManage.controller;
import com.event.EventManage.dto.ApiResponse;
import com.event.EventManage.dto.BookingRequest;
import com.event.EventManage.model.Booking;
import com.event.EventManage.service.BookingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class BookingController {
    private final BookingService bookingService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<Booking>>> getAllBookings(org.springframework.security.core.Authentication authentication) {
        String email = authentication.getName();
        log.info("Received request to get bookings for user: {}", email);
        return ResponseEntity.ok(ApiResponse.success(bookingService.getBookingsForUser(email), "Bookings retrieved successfully", HttpStatus.OK.value()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Booking>> getBookingById(@PathVariable String id, Authentication authentication) {
        log.info("Received request to get booking by ID: {}", id);
        Booking booking = bookingService.getBookingById(id);
        boolean isAdminOrStaff = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_STAFF"));
        if (!isAdminOrStaff && (booking.getUser() == null || !booking.getUser().getEmail().equalsIgnoreCase(authentication.getName()))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("Access denied to this booking", HttpStatus.FORBIDDEN.value()));
        }
        return ResponseEntity.ok(ApiResponse.success(booking, "Booking retrieved successfully", HttpStatus.OK.value()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Booking>> createBooking(@Valid @RequestBody BookingRequest request, Authentication authentication) {
        String userEmail = authentication.getName();
        log.info("Received request to create booking for user: {}", userEmail);
        Booking booking = bookingService.createBooking(request, userEmail);
        return new ResponseEntity<>(ApiResponse.success(booking, "Booking created successfully", HttpStatus.CREATED.value()), HttpStatus.CREATED);
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<ApiResponse<Booking>> updateBookingStatus(
            @PathVariable String id,
            @RequestParam String status) {
        log.info("Received request to update booking status for ID: {} to {}", id, status);
        Booking booking = bookingService.updateBookingStatus(id, status);
        return ResponseEntity.ok(ApiResponse.success(booking, "Booking status updated successfully", HttpStatus.OK.value()));
    }

    @PutMapping("/{id}/payment")
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<ApiResponse<Booking>> updateBookingPayment(
            @PathVariable String id,
            @RequestBody java.util.Map<String, Object> body) {
        java.math.BigDecimal paidAmount = java.math.BigDecimal.ZERO;
        if (body.get("paidAmount") != null && !body.get("paidAmount").toString().trim().isEmpty()) {
            try {
                paidAmount = new java.math.BigDecimal(body.get("paidAmount").toString().trim());
            } catch (NumberFormatException ex) {
                return ResponseEntity.badRequest()
                        .body(ApiResponse.error("Paid amount must be a valid number", HttpStatus.BAD_REQUEST.value()));
            }
            if (paidAmount.compareTo(java.math.BigDecimal.ZERO) < 0) {
                return ResponseEntity.badRequest()
                        .body(ApiResponse.error("Paid amount cannot be negative", HttpStatus.BAD_REQUEST.value()));
            }
        }
        String paymentNotes = body.get("paymentNotes") != null ? body.get("paymentNotes").toString() : "";
        if (paymentNotes.length() > 1000) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Payment notes must not exceed 1000 characters", HttpStatus.BAD_REQUEST.value()));
        }
        Booking booking = bookingService.updateBookingPayment(id, paidAmount, paymentNotes);
        return ResponseEntity.ok(ApiResponse.success(booking, "Payment details updated successfully", HttpStatus.OK.value()));
    }

    @DeleteMapping("/{id}/history")
    public ResponseEntity<ApiResponse<Void>> hideBookingFromHistory(
            @PathVariable String id,
            Authentication authentication) {
        String userEmail = authentication.getName();
        bookingService.hideBookingForUser(id, userEmail);
        return ResponseEntity.ok(ApiResponse.success(null, "Booking removed from your history", HttpStatus.OK.value()));
    }
}
