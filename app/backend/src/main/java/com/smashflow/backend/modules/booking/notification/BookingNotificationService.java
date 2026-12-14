package com.smashflow.backend.modules.booking.notification;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.smashflow.backend.modules.booking.recurring.model.RecurringBooking;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.modules.court.model.Court;
import com.smashflow.backend.modules.identity.auth.service.EmailService;
import com.smashflow.backend.modules.identity.user.model.User;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class BookingNotificationService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final EmailService emailService;

    // 1 & 2. Nhân viên hủy booking lẻ HOẶC hủy 1 buổi lẻ trong gói cố định
    public void sendBookingCancelledByStaff(Booking booking) {
        User customer = booking.getCustomer();
        String paymentNote = (booking.getPaymentStatus() == PaymentStatus.PAID
                || booking.getPaymentStatus() == PaymentStatus.SETTLED)
                ? "Đã thanh toán - Vui lòng liên hệ quầy/hotline để được hỗ trợ hoàn tiền hoặc đổi lịch."
                : "Chưa phát sinh thanh toán.";

        // Nếu có recurringBooking -> Hủy 1 buổi lẻ trong gói
        if (booking.getRecurringBooking() != null) {
            Long recurringId = booking.getRecurringBooking().getId();
            String subject = String.format("[SmashFlow] Thông báo hủy buổi đặt sân #%d (Gói #%d)",
                    booking.getId(), recurringId);
            String body = String.format(
                    "Chào %s,\n\n"
                            + "Một buổi trong gói lịch cố định của bạn đã bị hủy bởi nhân viên hệ thống:\n"
                            + "- Mã gói cố định: #%d\n"
                            + "- Mã buổi bị hủy: #%d\n"
                            + "- Sân: %s\n"
                            + "- Thời gian buổi bị hủy: %s (%s - %s)\n"
                            + "- Lý do hủy: %s\n\n"
                            + "Lưu ý: Các buổi còn lại trong gói lịch cố định của bạn vẫn giữ nguyên lịch bình thường. "
                            + "Vui lòng liên hệ quầy/hotline nếu bạn cần hỗ trợ sắp xếp buổi bù hoặc hoàn tiền cho buổi này.\n"
                            + "Xin lỗi bạn vì sự bất tiện này!\n\n"
                            + "Trân trọng,\nSmashFlow",
                    customer.getFullName(),
                    recurringId,
                    booking.getId(),
                    booking.getCourt().getName(),
                    booking.getBookingDate().format(DATE_FMT),
                    booking.getStartTime().format(TIME_FMT),
                    booking.getEndTime().format(TIME_FMT),
                    booking.getCancelReason());
            sendSafely(customer.getEmail(), subject, body);
            return;
        }

        // Ngược lại -> Hủy booking lẻ
        String subject = String.format("[SmashFlow] Thông báo hủy lịch đặt sân #%d", booking.getId());
        String body = String.format(
                "Chào %s,\n\n"
                        + "Lịch đặt sân lẻ của bạn đã bị hủy bởi nhân viên hệ thống:\n"
                        + "- Mã booking: #%d\n"
                        + "- Sân: %s\n"
                        + "- Thời gian: %s (%s - %s)\n"
                        + "- Lý do hủy: %s\n"
                        + "- Tình trạng thanh toán: %s\n\n"
                        + "Xin lỗi bạn vì sự bất tiện này!\n\n"
                        + "Trân trọng,\nSmashFlow",
                customer.getFullName(),
                booking.getId(),
                booking.getCourt().getName(),
                booking.getBookingDate().format(DATE_FMT),
                booking.getStartTime().format(TIME_FMT),
                booking.getEndTime().format(TIME_FMT),
                booking.getCancelReason(),
                paymentNote);
        sendSafely(customer.getEmail(), subject, body);
    }

    // 3. Nhân viên hủy cả gói cố định
    public void sendRecurringBookingCancelledByStaff(RecurringBooking recurring, List<Booking> cancelledSessions) {
        User customer = recurring.getCustomer();
        String dates = cancelledSessions.stream()
                .sorted(Comparator.comparing(Booking::getBookingDate))
                .map(b -> b.getBookingDate().format(DATE_FMT))
                .collect(Collectors.joining(", "));

        String subject = String.format("[SmashFlow] Thông báo hủy gói lịch cố định #%d", recurring.getId());
        String body = String.format(
                "Chào %s,\n\n"
                        + "Gói lịch cố định của bạn đã bị hủy bởi nhân viên hệ thống:\n"
                        + "- Mã gói cố định: #%d\n"
                        + "- Sân: %s\n"
                        + "- Thời gian gói: %s đến %s\n"
                        + "- Số buổi bị hủy: %d buổi (%s)\n"
                        + "- Lý do hủy: %s\n\n"
                        + "Nếu bạn đã thanh toán, vui lòng liên hệ quầy/hotline để được hỗ trợ hoàn tiền phần các buổi chưa sử dụng.\n"
                        + "Xin lỗi bạn vì sự bất tiện này!\n\n"
                        + "Trân trọng,\nSmashFlow",
                customer.getFullName(),
                recurring.getId(),
                recurring.getCourt().getName(),
                recurring.getStartDate().format(DATE_FMT),
                recurring.getEndDate().format(DATE_FMT),
                cancelledSessions.size(),
                dates,
                recurring.getCancelReason());
        sendSafely(customer.getEmail(), subject, body);
    }

    // 4. Nhân viên dời lịch
    public void sendBookingRescheduledByStaff(
            Booking booking, LocalDate oldDate, LocalTime oldStart, LocalTime oldEnd) {
        User customer = booking.getCustomer();
        String subject = String.format("[SmashFlow] Thông báo thay đổi lịch đặt sân #%d", booking.getId());
        String body = String.format(
                "Chào %s,\n\n"
                        + "Lịch đặt sân của bạn đã được nhân viên điều chỉnh sang thời gian mới:\n"
                        + "- Mã booking: #%d\n"
                        + "- Sân: %s\n"
                        + "- Lịch cũ: %s (%s - %s)\n"
                        + "- Lịch mới: %s (%s - %s)\n\n"
                        + "Nếu cần hỗ trợ thêm thông tin, vui lòng liên hệ trực tiếp với quầy/hotline của sân.\n\n"
                        + "Trân trọng,\nSmashFlow",
                customer.getFullName(),
                booking.getId(),
                booking.getCourt().getName(),
                oldDate.format(DATE_FMT), oldStart.format(TIME_FMT), oldEnd.format(TIME_FMT),
                booking.getBookingDate().format(DATE_FMT),
                booking.getStartTime().format(TIME_FMT),
                booking.getEndTime().format(TIME_FMT));
        sendSafely(customer.getEmail(), subject, body);
    }

    // 5 & 6. Bảo trì sân hoặc Đóng sân (dùng cho Chặng 2 ở CourtService)
    public void sendCourtIncidentEmails(Court court, List<Booking> cancelledBookings, boolean isClosed, String reason) {
        if (cancelledBookings == null || cancelledBookings.isEmpty()) {
            return;
        }

        // Gom theo từng khách hàng để mỗi khách chỉ nhận 1 mail tổng hợp
        Map<User, List<Booking>> byCustomer = cancelledBookings.stream()
                .collect(Collectors.groupingBy(Booking::getCustomer));

        String actionTitle = isClosed ? "đóng" : "bảo trì";
        String intro = isClosed
                ? String.format("Chúng tôi xin thông báo %s hiện đã ngừng hoạt động (đóng sân), dẫn đến các lịch đặt sân sắp tới của bạn đã bị hủy:", court.getName())
                : String.format("Hiện tại %s đang tạm ngưng hoạt động để bảo trì, dẫn đến các lịch đặt sân sắp tới của bạn đã bị hủy:", court.getName());

        for (Map.Entry<User, List<Booking>> entry : byCustomer.entrySet()) {
            User customer = entry.getKey();
            String bookingListText = entry.getValue().stream()
                    .sorted(Comparator.comparing(Booking::getBookingDate).thenComparing(Booking::getStartTime))
                    .map(b -> String.format("  + Mã #%d | Ngày %s (%s - %s)",
                            b.getId(),
                            b.getBookingDate().format(DATE_FMT),
                            b.getStartTime().format(TIME_FMT),
                            b.getEndTime().format(TIME_FMT)))
                    .collect(Collectors.joining("\n"));

            String subject = String.format("[SmashFlow] Thông báo %s %s - Hủy lịch đặt sân",
                    actionTitle, court.getName());
            String body = String.format(
                    "Chào %s,\n\n"
                            + "%s\n"
                            + "- Sân: %s\n"
                            + "- Lý do: %s\n"
                            + "- Các lịch đã bị hủy:\n%s\n\n"
                            + "Vui lòng liên hệ nhân viên quầy hoặc hotline của sân để được hỗ trợ đổi sân khác hoặc hoàn tiền sớm nhất.\n"
                            + "Rất mong bạn thông cảm cho sự bất tiện này!\n\n"
                            + "Trân trọng,\nSmashFlow",
                    customer.getFullName(),
                    intro,
                    court.getName(),
                    (reason != null && !reason.isBlank()) ? reason : "Sự cố kỹ thuật / bảo trì sân",
                    bookingListText);
            sendSafely(customer.getEmail(), subject, body);
        }
    }

    // 7. Xác nhận booking lẻ
    public void sendBookingConfirmed(Booking booking) {
        User customer = booking.getCustomer();
        String subject = String.format("[SmashFlow] Xác nhận đặt sân thành công #%d", booking.getId());
        String body = String.format(
                "Chào %s,\n\n"
                        + "Nhân viên đã xác nhận thanh toán và giữ lịch đặt sân cho bạn:\n"
                        + "- Mã booking: #%d (%s)\n"
                        + "- Sân: %s\n"
                        + "- Thời gian: %s (%s - %s)\n"
                        + "- Tiền sân: %,.0fđ\n\n"
                        + "Vui lòng đến sân đúng giờ để check-in. Chúc bạn có buổi chơi vui vẻ!\n\n"
                        + "Trân trọng,\nSmashFlow",
                customer.getFullName(),
                booking.getId(),
                booking.getBookingCode(),
                booking.getCourt().getName(),
                booking.getBookingDate().format(DATE_FMT),
                booking.getStartTime().format(TIME_FMT),
                booking.getEndTime().format(TIME_FMT),
                booking.getTotalAmount());
        sendSafely(customer.getEmail(), subject, body);
    }

    // 8. Xác nhận gói cố định
    public void sendRecurringBookingConfirmed(RecurringBooking recurring, List<Booking> confirmedSessions) {
        User customer = recurring.getCustomer();
        String subject = String.format("[SmashFlow] Xác nhận gói lịch cố định #%d thành công", recurring.getId());
        String body = String.format(
                "Chào %s,\n\n"
                        + "Gói lịch cố định của bạn đã được nhân viên xác nhận:\n"
                        + "- Mã gói cố định: #%d\n"
                        + "- Sân: %s\n"
                        + "- Thời gian gói: %s đến %s\n"
                        + "- Khung giờ: %s - %s\n"
                        + "- Số buổi đã xác nhận: %d buổi\n"
                        + "- Tổng tiền gói: %,.0fđ\n\n"
                        + "Chúc bạn có những buổi tập luyện thật tốt cùng SmashFlow!\n\n"
                        + "Trân trọng,\nSmashFlow",
                customer.getFullName(),
                recurring.getId(),
                recurring.getCourt().getName(),
                recurring.getStartDate().format(DATE_FMT),
                recurring.getEndDate().format(DATE_FMT),
                recurring.getStartTime().format(TIME_FMT),
                recurring.getEndTime().format(TIME_FMT),
                confirmedSessions.size(),
                recurring.getTotalAmount());
        sendSafely(customer.getEmail(), subject, body);
    }

    // 9. Tự động hủy booking lẻ do hết hạn
    public void sendBookingExpired(Booking booking) {
        User customer = booking.getCustomer();
        String subject = String.format("[SmashFlow] Lịch đặt sân #%d đã bị hủy do quá hạn", booking.getId());
        String body = String.format(
                "Chào %s,\n\n"
                        + "Lịch đặt sân của bạn đã tự động bị hủy do quá thời hạn thanh toán hoặc xác nhận:\n"
                        + "- Mã booking: #%d (%s)\n"
                        + "- Sân: %s\n"
                        + "- Thời gian: %s (%s - %s)\n"
                        + "- Lý do: %s\n\n"
                        + "Nếu bạn vẫn có nhu cầu đặt sân, vui lòng đặt lại lịch mới trên hệ thống.\n\n"
                        + "Trân trọng,\nSmashFlow",
                customer.getFullName(),
                booking.getId(),
                booking.getBookingCode(),
                booking.getCourt().getName(),
                booking.getBookingDate().format(DATE_FMT),
                booking.getStartTime().format(TIME_FMT),
                booking.getEndTime().format(TIME_FMT),
                booking.getCancelReason());
        sendSafely(customer.getEmail(), subject, body);
    }

    // 10. Tự động hủy gói cố định do hết hạn
    public void sendRecurringBookingExpired(RecurringBooking recurring) {
        User customer = recurring.getCustomer();
        String subject = String.format("[SmashFlow] Gói lịch cố định #%d đã bị hủy do quá hạn", recurring.getId());
        String body = String.format(
                "Chào %s,\n\n"
                        + "Gói lịch cố định của bạn đã tự động bị hủy do quá thời hạn thanh toán hoặc xác nhận:\n"
                        + "- Mã gói cố định: #%d\n"
                        + "- Sân: %s\n"
                        + "- Thời gian gói: %s đến %s (%s - %s)\n"
                        + "- Lý do: %s\n\n"
                        + "Nếu bạn vẫn có nhu cầu đặt gói, vui lòng tạo lại đơn mới trên hệ thống.\n\n"
                        + "Trân trọng,\nSmashFlow",
                customer.getFullName(),
                recurring.getId(),
                recurring.getCourt().getName(),
                recurring.getStartDate().format(DATE_FMT),
                recurring.getEndDate().format(DATE_FMT),
                recurring.getStartTime().format(TIME_FMT),
                recurring.getEndTime().format(TIME_FMT),
                recurring.getCancelReason());
        sendSafely(customer.getEmail(), subject, body);
    }

    // 11. Khách tự hủy booking lẻ (chuẩn bị sẵn để gắn khi có API khách hủy)
    public void sendBookingCancelledByCustomer(Booking booking) {
        User customer = booking.getCustomer();
        String subject = String.format("[SmashFlow] Xác nhận hủy lịch đặt sân #%d", booking.getId());
        String body = String.format(
                "Chào %s,\n\n"
                        + "Bạn đã hủy thành công lịch đặt sân sau:\n"
                        + "- Mã booking: #%d (%s)\n"
                        + "- Sân: %s\n"
                        + "- Thời gian: %s (%s - %s)\n"
                        + "- Lý do hủy: %s\n\n"
                        + "Cảm ơn bạn đã sử dụng dịch vụ của SmashFlow!\n\n"
                        + "Trân trọng,\nSmashFlow",
                customer.getFullName(),
                booking.getId(),
                booking.getBookingCode(),
                booking.getCourt().getName(),
                booking.getBookingDate().format(DATE_FMT),
                booking.getStartTime().format(TIME_FMT),
                booking.getEndTime().format(TIME_FMT),
                booking.getCancelReason() != null ? booking.getCancelReason() : "Khách hàng chủ động hủy");
        sendSafely(customer.getEmail(), subject, body);
    }

    // 12. Khách tự hủy gói cố định (chuẩn bị sẵn để gắn khi có API khách hủy)
    public void sendRecurringBookingCancelledByCustomer(RecurringBooking recurring, List<Booking> cancelledSessions) {
        User customer = recurring.getCustomer();
        String subject = String.format("[SmashFlow] Xác nhận hủy gói lịch cố định #%d", recurring.getId());
        String body = String.format(
                "Chào %s,\n\n"
                        + "Bạn đã hủy thành công gói lịch cố định sau:\n"
                        + "- Mã gói cố định: #%d\n"
                        + "- Sân: %s\n"
                        + "- Thời gian gói: %s đến %s\n"
                        + "- Số buổi đã hủy: %d buổi\n"
                        + "- Lý do hủy: %s\n\n"
                        + "Cảm ơn bạn đã sử dụng dịch vụ của SmashFlow!\n\n"
                        + "Trân trọng,\nSmashFlow",
                customer.getFullName(),
                recurring.getId(),
                recurring.getCourt().getName(),
                recurring.getStartDate().format(DATE_FMT),
                recurring.getEndDate().format(DATE_FMT),
                cancelledSessions != null ? cancelledSessions.size() : 0,
                recurring.getCancelReason() != null ? recurring.getCancelReason() : "Khách hàng chủ động hủy");
        sendSafely(customer.getEmail(), subject, body);
    }

    private void sendSafely(String to, String subject, String body) {
        if (to == null || to.isBlank()) {
            return;
        }
        try {
            emailService.send(to, subject, body);
        } catch (Exception ex) {
            // Không throw lỗi ra ngoài để tránh rollback thao tác hủy/dời lịch nếu Mailpit chưa bật
            log.warn("Không thể gửi email thông báo tới {}: {}", to, ex.getMessage());
        }
    }
}