
import axiosClient from "./axiosClient";

export const chatbotApi = {
  /**
   * Gửi tin nhắn đến SmashFlow AI Assistant.
   *
   * @param {Object} payload
   * @param {string} payload.message
   * @param {Array<{role: string, content: string}>} payload.history
   *
   * @returns {Promise<{reply: string}>}
   */
  sendMessage: async (payload) => {
    const response = await axiosClient.post(
      "/api/v1/chatbot/chat",
      {
        message: payload.message,
        history: payload.history ?? [],
      }
    );

    return response.data;
  },
};
