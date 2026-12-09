
import { useState } from "react";
import { MessageCircle, X } from "lucide-react";

import { useAuth } from "../hooks/useAuth";
import ChatbotWindow from "./chatbot/ChatbotWindow";

export default function ChatbotButton() {
  const { isAuthenticated, user } = useAuth();

  const [isOpen, setIsOpen] = useState(false);

  // Chỉ khách hàng đã đăng nhập mới được sử dụng chatbot.
  if (!isAuthenticated || user?.role !== "CUSTOMER") {
    return null;
  }

  return (
    <>
      <ChatbotWindow
        isOpen={isOpen}
        onClose={() => setIsOpen(false)}
      />

      <button
        type="button"
        onClick={() => setIsOpen((previous) => !previous)}
        aria-label={isOpen ? "Đóng trợ lý SmashFlow" : "Mở trợ lý SmashFlow"}
        aria-expanded={isOpen}
        aria-controls="smashflow-chatbot-window"
        className="fixed bottom-7 right-7 z-[61] grid h-14 w-14 place-items-center rounded-full bg-[#00C475] text-white shadow-lg transition hover:scale-105 hover:bg-[#00AD68] focus:outline-none focus:ring-4 focus:ring-emerald-200"
      >
        {isOpen ? (
          <X size={26} />
        ) : (
          <MessageCircle size={27} />
        )}
      </button>
    </>
  );
}
