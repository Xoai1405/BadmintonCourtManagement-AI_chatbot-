
package com.smashflow.backend.modules.chatbot.tool;

import java.util.List;
import java.util.Map;

import com.smashflow.backend.modules.chatbot.dto.GeminiChatRequest;

public final class GeminiToolDefinitions {

    private GeminiToolDefinitions() {
    }

    /**
     * Danh sách tất cả Tools cung cấp cho Gemini.
     */
    public static List<GeminiChatRequest.Tool> getTools() {

        return List.of(
                new GeminiChatRequest.Tool(
                        List.of(
                                searchActiveCourts(),
                                findAvailableCourts())));
    }

    /**
     * Function 1:
     * Tìm kiếm các sân đang hoạt động theo loại sân.
     */
    private static GeminiChatRequest.FunctionDeclaration searchActiveCourts() {

        return new GeminiChatRequest.FunctionDeclaration(
                "searchActiveCourts",

                """
                        Tìm danh sách sân cầu lông đang hoạt động
                        trong hệ thống SmashFlow.

                        Sử dụng khi khách hàng muốn xem các sân hiện có,
                        tìm sân theo loại hoặc cần thông tin sân.

                        Nếu khách hàng không chỉ định loại sân,
                        hãy tìm tất cả các loại sân đang hoạt động.

                        Function này chỉ tìm thông tin sân,
                        không xác nhận lịch còn trống theo ngày và giờ.
                        """,

                new GeminiChatRequest.FunctionParameters(
                        "OBJECT",

                        Map.of(
                                "courtType",
                                new GeminiChatRequest.ParameterProperty(
                                        "STRING",
                                        """
                                                Loại sân muốn tìm.
                                                Để trống nếu khách hàng muốn
                                                xem tất cả các loại sân.
                                                """,
                                        List.of(
                                                "STANDARD_OUTDOOR",
                                                "STANDARD_INDOOR",
                                                "VIP_INDOOR"))),

                        List.of()));
    }

    /**
     * Function 2:
     * Tìm các sân còn trống theo ngày và khung giờ.
     */
    private static GeminiChatRequest.FunctionDeclaration findAvailableCourts() {

        return new GeminiChatRequest.FunctionDeclaration(
                "findAvailableCourts",

                """
                        Kiểm tra danh sách sân cầu lông còn trống
                        trong một ngày và khoảng thời gian cụ thể.

                        Sử dụng khi khách hàng muốn biết sân nào
                        còn trống vào một ngày và khung giờ nhất định.

                        Chỉ gọi function khi đã xác định đủ:
                        - Ngày chơi.
                        - Giờ bắt đầu.
                        - Giờ kết thúc.

                        Ngày phải theo định dạng yyyy-MM-dd
                        và múi giờ Asia/Ho_Chi_Minh.

                        Giờ phải theo định dạng HH:mm
                        và phù hợp với các mốc 30 phút.

                        Nếu khách hàng chưa cung cấp đủ thông tin,
                        hãy hỏi thêm trước khi gọi function.

                        Nếu có loại sân cụ thể, hãy truyền courtType.
                        Nếu không, hãy tìm tất cả loại sân.
                        """,

                new GeminiChatRequest.FunctionParameters(
                        "OBJECT",

                        Map.of(
                                "date",
                                new GeminiChatRequest.ParameterProperty(
                                        "STRING",
                                        "Ngày cần kiểm tra, định dạng yyyy-MM-dd.",
                                        null),

                                "courtType",
                                new GeminiChatRequest.ParameterProperty(
                                        "STRING",
                                        "Loại sân cần tìm. Có thể bỏ trống.",
                                        List.of(
                                                "STANDARD_OUTDOOR",
                                                "STANDARD_INDOOR",
                                                "VIP_INDOOR")),

                                "startTime",
                                new GeminiChatRequest.ParameterProperty(
                                        "STRING",
                                        "Giờ bắt đầu, định dạng HH:mm.",
                                        null),

                                "endTime",
                                new GeminiChatRequest.ParameterProperty(
                                        "STRING",
                                        "Giờ kết thúc, định dạng HH:mm.",
                                        null)),

                        List.of(
                                "date",
                                "startTime",
                                "endTime")));
    }
}
