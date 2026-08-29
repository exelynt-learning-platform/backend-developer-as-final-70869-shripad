package com.exelynt.booking.controller;

import com.exelynt.booking.dto.ReservationRequest;
import com.exelynt.booking.dto.ReservationResponse;
import com.exelynt.booking.entity.ReservationStatus;
import com.exelynt.booking.service.ReservationService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(
            ReservationService reservationService) {

        this.reservationService = reservationService;
    }

    //user can create reservation for a resource
    //admin can create reservation for any resource
    @PostMapping
    public ResponseEntity<ReservationResponse> createReservation(
            @Valid @RequestBody ReservationRequest request,
            Authentication authentication) {

        String username = authentication.getName();

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(
                        reservationService.createReservation(
                                request,
                                username
                        )
                );
    }

    // =====================================================
    // GET RESERVATIONS
    // ADMIN -> ALL
    // USER -> OWN ONLY
    //
    // FILTER:
    // status
    // minPrice
    // maxPrice
    //
    // PAGINATION:
    // page
    // size
    //
    // SORTING:
    // sortBy
    // direction
    // =====================================================

    @GetMapping
    public ResponseEntity<Page<ReservationResponse>>
    getReservations(

            @RequestParam(required = false)
            ReservationStatus status,

            @RequestParam(required = false)
            BigDecimal minPrice,

            @RequestParam(required = false)
            BigDecimal maxPrice,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "10")
            int size,

            @RequestParam(defaultValue = "id")
            String sortBy,

            @RequestParam(defaultValue = "asc")
            String direction,

            Authentication authentication) {

        String username = authentication.getName();

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority()
                                .equals("ROLE_ADMIN"));

        if (isAdmin) {

            return ResponseEntity.ok(
                    reservationService.getAllReservations(
                            status,
                            minPrice,
                            maxPrice,
                            page,
                            size,
                            sortBy,
                            direction
                    )
            );
        }

        return ResponseEntity.ok(
                reservationService.getUserReservations(
                        username,
                        status,
                        minPrice,
                        maxPrice,
                        page,
                        size,
                        sortBy,
                        direction
                )
        );
    }

    //get reservation by id
    @GetMapping("/{id}")
    public ResponseEntity<ReservationResponse>
    getReservationById(
            @PathVariable Long id,
            Authentication authentication) {

        String username = authentication.getName();

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority()
                                .equals("ROLE_ADMIN"));

        return ResponseEntity.ok(
                reservationService.getReservationById(
                        id,
                        username,
                        isAdmin
                )
        );
    }

   //update reservation

    @PutMapping("/{id}")
    public ResponseEntity<ReservationResponse>
    updateReservation(
            @PathVariable Long id,
            @Valid @RequestBody ReservationRequest request,
            Authentication authentication) {

        String username = authentication.getName();

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority()
                                .equals("ROLE_ADMIN"));

        return ResponseEntity.ok(
                reservationService.updateReservation(
                        id,
                        request,
                        username,
                        isAdmin
                )
        );
    }

   
    // DELETE
    
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteReservation(
            @PathVariable Long id,
            Authentication authentication) {

        String username = authentication.getName();

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority()
                                .equals("ROLE_ADMIN"));

        reservationService.deleteReservation(
                id,
                username,
                isAdmin
        );

        return ResponseEntity.noContent().build();
    }
}