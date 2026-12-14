package com.smashflow.backend.modules.booking.single.service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.repository.BookingRepository;

/** Marks an unattended confirmed booking as no-show one hour after its end time. */
@Service
public class BookingNoShowJob {

    private static final Logger log = LoggerFactory.getLogger(BookingNoShowJob.class);
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final BookingRepository bookingRepo;
    private final BookingService bookingService;

    public BookingNoShowJob(BookingRepository bookingRepo, BookingService bookingService) {
        this.bookingRepo = bookingRepo;
        this.bookingService = bookingService;
    }

    // Runs every five minutes by default; configure with booking.no-show.fixed-delay-ms.
    @Scheduled(fixedDelayString = "${booking.no-show.fixed-delay-ms:300000}")
    public void markOverdueConfirmedBookingsAsNoShow() {
        LocalDateTime cutoff = LocalDateTime.now(VN_ZONE).minusHours(1);
        List<Long> bookingIds = bookingRepo.findConfirmedBookingIdsEndingAtOrBefore(
                BookingStatus.CONFIRMED, cutoff.toLocalDate(), cutoff.toLocalTime());

        int markedCount = 0;
        for (Long bookingId : bookingIds) {
            try {
                // Reuse the staff workflow: revalidate under a lock, settle payment,
                // and complete a recurring package if its final session has finished.
                bookingService.noShowBooking(bookingId);
                markedCount++;
            } catch (IllegalStateException ignored) {
                // A staff member may have checked in or changed the booking after it was queried.
            }
        }

        if (markedCount > 0) {
            log.info("Tự động chuyển {} booking quá giờ thành NO_SHOW", markedCount);
        }
    }
}
