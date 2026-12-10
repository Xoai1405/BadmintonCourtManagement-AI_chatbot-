
-- =========================================================
-- V17: Seed initial FAQ knowledge from faq-vi.md
--
-- Source: src/main/resources/chatbot/faq-vi.md
-- Total: 25 FAQs
-- All imported FAQs are initially PUBLISHED.
-- =========================================================

INSERT INTO public.faqs (
    question,
    answer,
    category,
    keywords,
    status,
    created_by,
    updated_by,
    created_at,
    updated_at
)
VALUES

-- =========================================================
-- 1. GENERAL - GIỚI THIỆU
-- =========================================================

(
    'SmashFlow là gì?',
    $$SmashFlow là hệ thống hỗ trợ khách hàng tìm hiểu, lựa chọn và đặt sân cầu lông. Hệ thống cung cấp thông tin sân, lịch sân, bảng giá và các chức năng quản lý booking.$$,
    'GENERAL',
    'SmashFlow, giới thiệu, hệ thống, nền tảng, đặt sân',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

(
    'SmashFlow hỗ trợ những chức năng nào?',
    $$Khách hàng có thể đăng ký, đăng nhập, xác thực email, xem danh sách sân, xem chi tiết sân, kiểm tra lịch trống, đặt sân đơn, đặt sân định kỳ và xem lịch sử booking.$$,
    'GENERAL',
    'chức năng, tính năng, đăng ký, đăng nhập, xem sân, booking, đặt sân',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

-- =========================================================
-- 2. ACCOUNT - TÀI KHOẢN
-- =========================================================

(
    'Làm thế nào để đăng ký tài khoản?',
    $$Khách hàng cần cung cấp họ tên, email, số điện thoại và mật khẩu. Mật khẩu phải có tối thiểu 8 ký tự. Sau khi đăng ký, hệ thống tạo tài khoản khách hàng và gửi email chứa liên kết xác thực.$$,
    'ACCOUNT',
    'đăng ký, tạo tài khoản, email, số điện thoại, mật khẩu',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

(
    'Tại sao tôi phải xác thực email?',
    $$Tài khoản phải xác thực email thành công mới có thể đăng nhập. Sau khi đăng ký, khách hàng cần mở email được gửi từ SmashFlow và sử dụng liên kết xác thực.$$,
    'ACCOUNT',
    'xác thực email, xác minh email, kích hoạt tài khoản',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

(
    'Link xác thực email có hiệu lực bao lâu?',
    $$Liên kết xác thực email có hiệu lực trong 24 giờ. Link đã sử dụng hoặc hết hạn không thể sử dụng lại.$$,
    'ACCOUNT',
    'link xác thực, email, hết hạn, thời hạn xác thực, 24 giờ',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

(
    'Tôi đăng nhập SmashFlow bằng thông tin nào?',
    $$Khách hàng có thể đăng nhập bằng email hoặc số điện thoại cùng mật khẩu đã đăng ký. Tài khoản phải đang hoạt động và đã xác thực email.$$,
    'ACCOUNT',
    'đăng nhập, login, email, số điện thoại, mật khẩu',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

(
    'Tôi quên mật khẩu thì phải làm gì?',
    $$Khách hàng sử dụng chức năng Quên mật khẩu, nhập email đã đăng ký và kiểm tra hộp thư để nhận liên kết đặt lại mật khẩu.

Liên kết đặt lại mật khẩu có hiệu lực trong 30 phút.$$,
    'ACCOUNT',
    'quên mật khẩu, reset password, đặt lại mật khẩu, link reset',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

(
    'Tôi chưa nhận được email xác thực thì phải làm sao?',
    $$Khách hàng có thể sử dụng chức năng gửi lại email xác thực bằng email hoặc số điện thoại đã đăng ký.

Hệ thống áp dụng giới hạn gửi email để tránh lạm dụng. Nếu chưa thể gửi lại, khách hàng nên chờ một khoảng thời gian rồi thử lại.$$,
    'ACCOUNT',
    'không nhận email, gửi lại email xác thực, resend email, xác thực tài khoản',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

-- =========================================================
-- 3. COURT - THÔNG TIN SÂN
-- =========================================================

(
    'SmashFlow có những loại sân nào?',
    $$SmashFlow hiện khai báo ba loại sân:

- STANDARD_OUTDOOR: Sân tiêu chuẩn ngoài trời.
- STANDARD_INDOOR: Sân tiêu chuẩn trong nhà.
- VIP_INDOOR: Sân VIP trong nhà.$$,
    'COURT',
    'loại sân, sân ngoài trời, sân trong nhà, sân VIP, STANDARD_OUTDOOR, STANDARD_INDOOR, VIP_INDOOR',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

(
    'Giá thuê sân được tính như thế nào?',
    $$Hệ thống có hai mức giá theo giờ cho từng loại sân:

- Giá giờ bình thường.
- Giá giờ cao điểm.

Giá cụ thể được cấu hình trong hệ thống quản lý và có thể thay đổi. Tổng tiền booking được backend tính dựa trên từng khoảng thời gian 30 phút và mức giá tương ứng.$$,
    'COURT',
    'giá thuê sân, giá sân, tính tiền, giá bình thường, giá cao điểm, giá booking',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

(
    'Giờ cao điểm được xác định như thế nào?',
    $$Khung giờ cao điểm được cấu hình trong hệ thống. Một slot được xem là cao điểm khi toàn bộ khoảng thời gian 30 phút của slot nằm trong khung giờ cao điểm đã cấu hình.

Không tự suy đoán khung giờ cao điểm nếu chưa có dữ liệu xác nhận.$$,
    'COURT',
    'giờ cao điểm, peak hour, slot cao điểm, giá cao điểm, 30 phút',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

(
    'Giờ hoạt động của sân là bao nhiêu?',
    $$Giờ mở cửa và đóng cửa được cấu hình trong hệ thống quản lý. Không có một khung giờ cố định để trợ lý tự khẳng định. Khách hàng nên kiểm tra thông tin giờ hoạt động được hiển thị trên website SmashFlow.$$,
    'COURT',
    'giờ hoạt động, giờ mở cửa, giờ đóng cửa, thời gian hoạt động',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

-- =========================================================
-- 4. BOOKING - ĐẶT SÂN
-- =========================================================

(
    'Làm thế nào để đặt sân đơn?',
    $$Khách hàng chọn sân muốn chơi, ngày chơi, giờ bắt đầu và giờ kết thúc rồi tiến hành đặt sân trên website.

Hệ thống sẽ kiểm tra trạng thái sân, thời gian đặt, khung giờ hoạt động và lịch booking hiện có trước khi tạo booking.$$,
    'BOOKING',
    'đặt sân đơn, booking đơn, tạo booking, thuê sân',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

(
    'Khung giờ đặt sân được quy định như thế nào?',
    $$Thời gian đặt sân phải theo các mốc 30 phút, ví dụ 18:00, 18:30 hoặc 19:00.

Giờ kết thúc phải sau giờ bắt đầu. Không thể đặt lịch đã qua hoặc nằm ngoài giờ hoạt động được cấu hình.$$,
    'BOOKING',
    'khung giờ đặt sân, thời lượng, 30 phút, giờ bắt đầu, giờ kết thúc',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

(
    'Làm thế nào để biết sân còn trống?',
    $$Khách hàng có thể truy cập chức năng xem lịch trống của sân theo ngày.

Hệ thống hiển thị các slot theo ba trạng thái:

- AVAILABLE: Còn trống.
- BOOKED: Đã có booking chiếm chỗ.
- PAST: Khung giờ đã qua.

Các booking đang chờ xử lý, đã xác nhận hoặc đang sử dụng sân đều được tính là chiếm chỗ.$$,
    'BOOKING',
    'sân trống, lịch trống, availability, AVAILABLE, BOOKED, PAST, kiểm tra lịch',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

(
    'Booking mới được giữ chỗ trong bao lâu?',
    $$Khi khách hàng tạo booking đơn thành công, booking bắt đầu ở trạng thái PENDING và UNPAID.

Thời hạn giữ chỗ ban đầu là 10 phút. Khách hàng cần thực hiện bước thanh toán/thông báo thanh toán theo quy trình của hệ thống trong thời hạn này.$$,
    'BOOKING',
    'giữ chỗ, thời hạn booking, PENDING, UNPAID, 10 phút, booking hết hạn',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

-- =========================================================
-- 5. PAYMENT - THANH TOÁN
-- =========================================================

(
    'Sau khi tạo booking tôi cần làm gì?',
    $$Khách hàng cần làm theo hướng dẫn thanh toán được hiển thị trong quy trình booking. Sau khi thực hiện thanh toán, khách hàng cần sử dụng chức năng thông báo đã thanh toán trên hệ thống để nhân viên kiểm tra và xác nhận.$$,
    'PAYMENT',
    'thanh toán booking, thông báo đã thanh toán, chuyển khoản, xác nhận',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

(
    'Sau khi thông báo đã thanh toán, booking có được xác nhận ngay không?',
    $$Không nhất thiết. Trong luồng booking đơn hiện tại, hệ thống ghi nhận khách hàng đã thông báo thanh toán bằng chuyển khoản. Nhân viên vẫn cần thực hiện bước xác nhận booking.

Việc hệ thống ghi nhận thông báo thanh toán không đồng nghĩa chatbot hoặc AI đã xác minh giao dịch ngân hàng.$$,
    'PAYMENT',
    'xác nhận thanh toán, xác nhận booking, nhân viên xác nhận, giao dịch ngân hàng',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

-- =========================================================
-- 6. RECURRING BOOKING - ĐẶT SÂN ĐỊNH KỲ
-- =========================================================

(
    'Đặt sân định kỳ là gì?',
    $$Đặt sân định kỳ cho phép khách hàng lựa chọn một sân, khung giờ cố định, các ngày trong tuần và khoảng thời gian áp dụng để tạo một gói gồm nhiều buổi chơi.$$,
    'RECURRING_BOOKING',
    'đặt sân định kỳ, recurring booking, booking cố định, gói nhiều buổi',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

(
    'Đặt sân định kỳ cần cung cấp thông tin gì?',
    $$Khách hàng cần chọn:

- Sân muốn đặt.
- Giờ bắt đầu và giờ kết thúc.
- Các ngày trong tuần muốn chơi.
- Ngày bắt đầu và ngày kết thúc chu kỳ.

Hệ thống sẽ kiểm tra lịch, tính tổng số buổi và tính giá gói.$$,
    'RECURRING_BOOKING',
    'đăng ký định kỳ, thông tin đặt sân định kỳ, ngày trong tuần, chu kỳ, giờ cố định',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

(
    'Nếu một buổi trong gói định kỳ bị trùng lịch thì sao?',
    $$Hệ thống kiểm tra xung đột lịch của từng buổi. Khi có ít nhất một buổi bị trùng, hệ thống không cho phép hoàn tất tạo gói đặt sân định kỳ.

Khách hàng cần điều chỉnh lịch phù hợp trước khi tạo gói.$$,
    'RECURRING_BOOKING',
    'trùng lịch, xung đột booking, recurring, lịch định kỳ',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

(
    'Đặt sân định kỳ có được giảm giá không?',
    $$Hệ thống có cơ chế áp dụng chiết khấu theo thời lượng của chu kỳ đặt sân và cấu hình chiết khấu đang hoạt động.

Phần trăm chiết khấu cụ thể phụ thuộc cấu hình hiện tại. Không tự suy đoán hoặc cam kết một mức giảm giá cố định.$$,
    'RECURRING_BOOKING',
    'giảm giá, chiết khấu, discount, đặt sân định kỳ, ưu đãi',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

-- =========================================================
-- 7. SERVICE - DỊCH VỤ BỔ SUNG
-- =========================================================

(
    'SmashFlow có những nhóm dịch vụ bổ sung nào?',
    $$Danh mục dịch vụ có các nhóm:

- DRINK: Đồ uống.
- RACKET_RENTAL: Thuê vợt.
- OTHER: Dịch vụ khác.

Tình trạng dịch vụ có thể là ACTIVE hoặc OUT_OF_STOCK.

Khách hàng cần kiểm tra thông tin dịch vụ thực tế được hiển thị trong hệ thống.$$,
    'SERVICE',
    'dịch vụ bổ sung, đồ uống, thuê vợt, DRINK, RACKET_RENTAL, OTHER',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

-- =========================================================
-- 8. CHATBOT - GIỚI HẠN TRỢ LÝ AI
-- =========================================================

(
    'Chatbot có thể tự đặt sân cho khách hàng không?',
    $$Không. SmashFlow AI Assistant trong phiên bản hiện tại chỉ có nhiệm vụ tư vấn, giải đáp và hướng dẫn khách hàng. Chatbot không tự tạo booking, không thanh toán và không thay đổi dữ liệu hệ thống.$$,
    'CHATBOT',
    'AI đặt sân, chatbot đặt sân, tự tạo booking, giới hạn chatbot, thanh toán',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),

(
    'Chatbot có thể xác nhận sân còn trống hoặc báo giá hiện tại không?',
    $$Chỉ khi được kết nối với các công cụ tra cứu dữ liệu thực tế của SmashFlow. Khi chưa có kết nối đó, chatbot không thể xác nhận lịch trống hoặc giá hiện tại.$$,
    'CHATBOT',
    'chatbot tìm sân, AI kiểm tra lịch, báo giá, giá hiện tại, availability',
    'PUBLISHED',
    NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

-- Verify the number of imported FAQs after migration.
DO $$
DECLARE
    imported_count BIGINT;
BEGIN
    SELECT COUNT(*)
    INTO imported_count
    FROM public.faqs
    WHERE status = 'PUBLISHED';

    IF imported_count < 25 THEN
        RAISE EXCEPTION
            'FAQ seed verification failed. Expected at least 25 published FAQs, found %',
            imported_count;
    END IF;
END $$;
