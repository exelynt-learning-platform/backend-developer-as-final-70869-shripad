package com.exelynt.booking.service;

import com.exelynt.booking.dto.ReservationRequest;
import com.exelynt.booking.dto.ReservationResponse;
import com.exelynt.booking.entity.Reservation;
import com.exelynt.booking.entity.ReservationStatus;
import com.exelynt.booking.entity.Resource;
import com.exelynt.booking.entity.User;
import com.exelynt.booking.exception.ResourceNotFoundException;
import com.exelynt.booking.repository.ReservationRepository;
import com.exelynt.booking.repository.ResourceRepository;
import com.exelynt.booking.repository.UserRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final ResourceRepository resourceRepository;
    private final UserRepository userRepository;

    public ReservationService(
            ReservationRepository reservationRepository,
            ResourceRepository resourceRepository,
            UserRepository userRepository) {

        this.reservationRepository = reservationRepository;
        this.resourceRepository = resourceRepository;
        this.userRepository = userRepository;
    }

    // =====================================================
    // CREATE RESERVATION
    // USER + ADMIN
    // =====================================================

    public ReservationResponse createReservation(
            ReservationRequest request,
            String username) {

        User user = userRepository.findByUsername(username)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User not found: " + username));

        Resource resource = resourceRepository.findById(
                request.getResourceId()
        ).orElseThrow(() ->
                new ResourceNotFoundException(
                        "Resource not found with id: "
                                + request.getResourceId()));

        validateTime(request);

        // Check resource booking conflict
        boolean conflict =
                reservationRepository
                        .existsByResourceIdAndStartTimeLessThanAndEndTimeGreaterThan(
                                request.getResourceId(),
                                request.getEndTime(),
                                request.getStartTime()
                        );

        if (conflict) {
            throw new IllegalArgumentException(
                    "Resource is already booked for the selected time"
            );
        }

        Reservation reservation = new Reservation();

        reservation.setUser(user);
        reservation.setResource(resource);
        reservation.setStartTime(request.getStartTime());
        reservation.setEndTime(request.getEndTime());

        // Price is taken from Resource
        reservation.setPrice(resource.getPrice());

        // New reservation always starts as PENDING
        reservation.setStatus(ReservationStatus.PENDING);

        Reservation savedReservation =
                reservationRepository.save(reservation);

        return convertToResponse(savedReservation);
    }


    // GET ALL RESERVATIONS
    // ADMIN
    // FILTER + PAGINATION + SORTING
   

    public Page<ReservationResponse> getAllReservations(
            ReservationStatus status,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            int page,
            int size,
            String sortBy,
            String direction) {

        Pageable pageable = createPageable(
                page,
                size,
                sortBy,
                direction
        );

        Specification<Reservation> specification =
                buildSpecification(
                        status,
                        minPrice,
                        maxPrice
                );

        return reservationRepository
                .findAll(specification, pageable)
                .map(this::convertToResponse);
    }

    
    // GET USER RESERVATIONS
    // USER -> OWN ONLY
    // FILTER + PAGINATION + SORTING
   

    public Page<ReservationResponse> getUserReservations(
            String username,
            ReservationStatus status,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            int page,
            int size,
            String sortBy,
            String direction) {

        User user = userRepository.findByUsername(username)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User not found: " + username));

        Pageable pageable = createPageable(
                page,
                size,
                sortBy,
                direction
        );

        Specification<Reservation> specification =
                buildSpecification(
                        status,
                        minPrice,
                        maxPrice
                );

        // USER -> own reservations only
        specification = specification.and(
                (root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(
                                root.get("user"),
                                user
                        )
        );

        return reservationRepository
                .findAll(specification, pageable)
                .map(this::convertToResponse);
    }

    
    // GET BY ID
    // USER -> OWN
    // ADMIN -> ANY
   

    public ReservationResponse getReservationById(
            Long id,
            String username,
            boolean isAdmin) {

        Reservation reservation =
                reservationRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Reservation not found with id: "
                                                + id));

        checkOwnership(
                reservation,
                username,
                isAdmin
        );

        return convertToResponse(reservation);
    }

   
    // UPDATE RESERVATION
    // USER -> OWN
    // ADMIN -> ANY
    

    public ReservationResponse updateReservation(
            Long id,
            ReservationRequest request,
            String username,
            boolean isAdmin) {

        Reservation reservation =
                reservationRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Reservation not found with id: "
                                                + id));

        checkOwnership(
                reservation,
                username,
                isAdmin
        );

        Resource resource =
                resourceRepository.findById(
                        request.getResourceId()
                ).orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Resource not found with id: "
                                        + request.getResourceId()));

        validateTime(request);

        // Check conflict with another reservation
        boolean conflict =
                reservationRepository
                        .existsByResourceIdAndStartTimeLessThanAndEndTimeGreaterThanAndIdNot(
                                request.getResourceId(),
                                request.getEndTime(),
                                request.getStartTime(),
                                id
                        );

        if (conflict) {
            throw new IllegalArgumentException(
                    "Resource is already booked for the selected time"
            );
        }

        reservation.setResource(resource);
        reservation.setStartTime(request.getStartTime());
        reservation.setEndTime(request.getEndTime());

        // Price always comes from Resource
        reservation.setPrice(resource.getPrice());

        // Keep existing status during normal user update
        // ADMIN can change status separately if required
        

        Reservation updatedReservation =
                reservationRepository.save(reservation);

        return convertToResponse(updatedReservation);
    }

    
    // DELETE RESERVATION
    // USER -> OWN
    // ADMIN -> ANY
    

    public void deleteReservation(
            Long id,
            String username,
            boolean isAdmin) {

        Reservation reservation =
                reservationRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Reservation not found with id: "
                                                + id));

        checkOwnership(
                reservation,
                username,
                isAdmin
        );

        reservationRepository.delete(reservation);
    }


    // SPECIFICATION
  

    private Specification<Reservation> buildSpecification(
            ReservationStatus status,
            BigDecimal minPrice,
            BigDecimal maxPrice) {

        Specification<Reservation> specification =
                (root, query, criteriaBuilder) ->
                        criteriaBuilder.conjunction();

        // Filter by status
        if (status != null) {

            specification = specification.and(
                    (root, query, criteriaBuilder) ->
                            criteriaBuilder.equal(
                                    root.get("status"),
                                    status
                            )
            );
        }

        // Minimum price
        if (minPrice != null) {

            specification = specification.and(
                    (root, query, criteriaBuilder) ->
                            criteriaBuilder.greaterThanOrEqualTo(
                                    root.get("price"),
                                    minPrice
                            )
            );
        }

        // Maximum price
        if (maxPrice != null) {

            specification = specification.and(
                    (root, query, criteriaBuilder) ->
                            criteriaBuilder.lessThanOrEqualTo(
                                    root.get("price"),
                                    maxPrice
                            )
            );
        }

        return specification;
    }

    
    // PAGINATION + SORTING
    

    private Pageable createPageable(
            int page,
            int size,
            String sortBy,
            String direction) {

        if (page < 0) {
            page = 0;
        }

        if (size < 1) {
            size = 10;
        }

        Sort.Direction sortDirection =
                "desc".equalsIgnoreCase(direction)
                        ? Sort.Direction.DESC
                        : Sort.Direction.ASC;

        return PageRequest.of(
                page,
                size,
                Sort.by(sortDirection, sortBy)
        );
    }

    // CHECK OWNERSHIP

    private void checkOwnership(
            Reservation reservation,
            String username,
            boolean isAdmin) {

        if (!isAdmin &&
                !reservation.getUser()
                        .getUsername()
                        .equals(username)) {

            throw new AccessDeniedException(
                    "You are not allowed to access this reservation");
        }
    }

    //Time validation: start time must be before end time
    private void validateTime(
            ReservationRequest request) {

        if (!request.getStartTime()
                .isBefore(request.getEndTime())) {

            throw new IllegalArgumentException(
                    "Start time must be before end time"
            );
        }
    }

    
    // CONVERT TO RESPONSE DTO

    private ReservationResponse convertToResponse(
            Reservation reservation) {

        return new ReservationResponse(
                reservation.getId(),
                reservation.getResource().getId(),
                reservation.getResource().getName(),
                reservation.getUser().getUsername(),
                reservation.getStartTime(),
                reservation.getEndTime(),
                reservation.getPrice(),
                reservation.getStatus()
        );
    }
}