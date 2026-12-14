
import axiosClient from "./axiosClient";


// Chỉ bật Mock trong môi trường development.
const MOCK_MODE =
  import.meta.env.DEV &&
  import.meta.env.VITE_CHATBOT_MOCK === "true";

const mockChatbotResponse = {
  reply: `
Mình tìm thấy một số sân phù hợp với yêu cầu của bạn:

Dưới đây là thông tin các sân đang có sẵn.
  `,
  courts: [
    {
      id: 1,
      name: "Sân cầu lông A",
      courtType: "STANDARD_INDOOR",
      imageUrl: "",
      description: "Sân cầu lông trong nhà, không gian thoáng mát.",
      status: "ACTIVE",
      priceNormalHour: 100000,
      pricePeakHour: 140000,
      available: true,
      date: "2026-12-10",
      startTime: "18:00:00",
      endTime: "19:00:00",
      totalPrice: 140000,
      currency: "VND",
    },
    {
      id: 2,
      name: "Sân cầu lông VIP",
      courtType: "VIP_INDOOR",
      imageUrl: "",
      description: "Sân VIP trong nhà, phù hợp cho các trận đấu giao hữu.",
      status: "ACTIVE",
      priceNormalHour: 120000,
      pricePeakHour: 160000,
      available: true,
      date: "2026-12-10",
      startTime: "18:00:00",
      endTime: "19:00:00",
      totalPrice: 160000,
      currency: "VND",
    },
  ],
};

export const chatbotApi = {
  getSupport: async () => (await axiosClient.get("/api/v1/chatbot/support")).data,
  sendMessage: async (payload) => {
    if (MOCK_MODE) {
      console.log("[Chatbot Mock] Request:", payload);

      return mockChatbotResponse;
    }

    const response = await axiosClient.post(
      "/api/v1/chatbot/chat",
      {
        message: payload.message,
        history: payload.history ?? [],
        bookingDraft: payload.bookingDraft ?? null,
        action: payload.action ?? null,
        courtId: payload.courtId ?? null,
      }
    );

    return response.data;
  },
};
