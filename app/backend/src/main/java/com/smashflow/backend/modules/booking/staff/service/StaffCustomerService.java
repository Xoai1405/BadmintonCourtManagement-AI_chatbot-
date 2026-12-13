package com.smashflow.backend.modules.booking.staff.service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.repository.BookingRepository;
import com.smashflow.backend.modules.booking.staff.dto.request.StaffCreateNewCustomerAccountRequest;
import com.smashflow.backend.modules.booking.staff.dto.response.StaffCustomerResponse;
import com.smashflow.backend.modules.booking.staff.dto.response.StaffNewCustomerAccountReponse;
import com.smashflow.backend.modules.identity.auth.dto.response.RegisterResponse;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.model.enums.Role;
import com.smashflow.backend.modules.identity.user.model.enums.UserStatus;
import com.smashflow.backend.modules.identity.user.repository.UserRepository;
import com.smashflow.backend.modules.identity.auth.security.PasswordGeneratorRandom;
import com.smashflow.backend.modules.identity.auth.service.EmailService;

import lombok.RequiredArgsConstructor;

/**
 * Tìm khách hàng cho màn hình tạo booking tại quầy (nhân viên).
 */
@Service
@RequiredArgsConstructor
public class StaffCustomerService {

    // Từ 3 lượt đặt trở lên được xem là khách quen
    private static final long FREQUENT_CUSTOMER_THRESHOLD = 3;
    private static final int MAX_RESULTS = 50;

    private final UserRepository userRepo;
    private final BookingRepository bookingRepo;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    /**
     * Tìm khách theo tên / SĐT / email (gần đúng, không phân biệt hoa thường),
     * kèm số lượt đặt và cờ khách quen. Tham số null hoặc rỗng = bỏ qua điều kiện
     * đó.
     */
    @Transactional(readOnly = true)
    public List<StaffCustomerResponse> searchCustomers(String name, String phone, String email) {

        List<User> customers = userRepo.searchCustomersNewestFirst(
                Role.CUSTOMER,
                normalizeText(name),
                normalizePhone(phone),
                normalizeText(email),
                PageRequest.of(0, MAX_RESULTS));

        if (customers.isEmpty()) {
            return List.of();
        }

        Map<Long, long[]> bookingCounts = countBookings(customers);

        return customers.stream()
                .map(user -> toResponse(user, bookingCounts.getOrDefault(user.getId(), new long[3])))
                .toList();
    }

    // Đếm lượt đặt của tất cả khách trong 1 query (tránh N+1): [lẻ, gói, buổi trong gói]
    private Map<Long, long[]> countBookings(List<User> customers) {
        List<Long> customerIds = customers.stream().map(User::getId).toList();
        Map<Long, long[]> bookingCounts = new HashMap<>();
        for (Object[] row : bookingRepo.countBookingBreakdownByCustomerIds(customerIds, BookingStatus.CANCELLED)) {
            bookingCounts.put((Long) row[0], new long[] {
                    ((Number) row[1]).longValue(),
                    ((Number) row[2]).longValue(),
                    ((Number) row[3]).longValue() });
        }
        return bookingCounts;
    }

    private StaffCustomerResponse toResponse(User user, long[] counts) {
        long singleBookings = counts[0];
        long recurringPackages = counts[1];
        long totalBookings = singleBookings + recurringPackages;
        return new StaffCustomerResponse(
                user.getId(),
                user.getFullName(),
                user.getPhoneNumber(),
                user.getEmail(),
                user.getStatus() == null ? null : user.getStatus().name(),
                totalBookings,
                singleBookings,
                recurringPackages,
                counts[2],
                totalBookings >= FREQUENT_CUSTOMER_THRESHOLD);
    }

    private String normalizeText(String value) {
        return value == null ? "" : value.trim();
    }

    // Bỏ ký tự không phải số và đầu số 0 / 84 để "0914..." khớp cả "+84914..."
    private String normalizePhone(String phone) {
        return phone == null ? "" : phone.replaceAll("\\D", "").replaceFirst("^(84|0)", "");
    }

    @Transactional
    // Tạo tài khoản cho khách vãng lai
    public StaffNewCustomerAccountReponse createNewCustomerAccount(StaffCreateNewCustomerAccountRequest request) {
        if (userRepo.existsByEmail(request.email())) {
            throw new IllegalArgumentException("Email đã được sử dụng");
        }

        if (userRepo.existsByPhoneNumber(request.phoneNumber())) {
            throw new IllegalArgumentException("Số điện thoại đã được sử dụng");
        }

        // Tạo mật khẩu random 10 kí tự
        String rawPassword = PasswordGeneratorRandom.generate(10);

        User user = new User();
        user.setFullName(request.nameCustomer());
        user.setEmail(request.email());
        user.setPhoneNumber(request.phoneNumber());
        user.setRole(Role.CUSTOMER);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setStatus(UserStatus.ACTIVE);
        user.setCreatedAt(LocalDateTime.now());
        user.setEmailVerified(true);

        user = userRepo.save(user);

        String emailBody = """
                Xin chào %s,

                Tài khoản của bạn tại SmashFlow đã được nhân viên hỗ trợ khởi tạo thành công. Bạn có thể sử dụng thông tin dưới đây để đăng nhập và theo dõi lịch sử giao dịch/đặt lịch bất cứ lúc nào:

                - Email đăng nhập: %s
                - Mật khẩu: %s
                - Đường dẫn đăng nhập: %s

                *Lưu ý bảo mật:
                - Vui lòng lưu giữ email này để tiện tra cứu mật khẩu cho những lần đăng nhập sau.
                - Để tăng cường bảo mật, bạn nên đổi sang mật khẩu cá nhân sau khi đăng nhập thành công.
                - Không chia sẻ mật khẩu này cho bất kỳ ai.

                Nếu bạn không yêu cầu tạo tài khoản này hoặc cần hỗ trợ thêm, vui lòng liên hệ với chúng tôi qua số điện thoại 0900 XXX XXX hoặc phản hồi trực tiếp qua email: Staff@gmail.com.

                Trân trọng,
                Đội ngũ SmashFlow"""
                .formatted(
                        user.getFullName(),
                        user.getEmail(),
                        rawPassword,
                        "http://localhost:5173/login" // Đổi url khi deploy xong
                );

        emailService.send(user.getEmail(), "Đăng kí tài khoản tại quầy thành công", emailBody);

        return new StaffNewCustomerAccountReponse(user.getId(), user.getFullName(), user.getEmail(),
                user.getPhoneNumber());
    }
}
