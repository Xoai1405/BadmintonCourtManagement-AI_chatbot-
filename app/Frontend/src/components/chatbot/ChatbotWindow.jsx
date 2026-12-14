import { DAY_LABELS } from "../../utils/bookingWeekdays";
import { useNavigate } from "react-router-dom";
import { useAuth } from "../../hooks/useAuth";
import { loadChatbotDraft, saveChatbotDraft, clearChatbotDrafts, draftNavigationState } from "../../utils/chatbotBookingDraft";
import { useEffect, useRef, useState } from "react";
import {
  Bot,
  X,
  Send,
  RotateCcw,
  Sparkles,
  LoaderCircle,
  Search,
  CalendarCheck,
  BadgeDollarSign,
  HelpCircle,
} from "lucide-react";

import { chatbotApi } from "../../api/chatbotApi";
import ChatbotMessage from "./ChatbotMessage";
import ChatbotCourtCard from "./ChatbotCourtCard";

// Các câu hỏi gợi ý khi bắt đầu cuộc trò chuyện.
const QUICK_PROMPTS = [
  {
    label: "Tìm sân cầu lông",
    message: "Hãy liệt kê những sân cầu lông đang hoạt động trên SmashFlow.",
    icon: Search,
  },
  {
    label: "Kiểm tra lịch trống",
    message: "Tôi muốn kiểm tra lịch sân còn trống.",
    icon: CalendarCheck,
  },
  {
    label: "Tìm hiểu giá thuê sân",
    message: "Cho tôi biết cách tính giá thuê sân trên SmashFlow.",
    icon: BadgeDollarSign,
  },
  {
    label: "Hỏi về SmashFlow",
    message: "Bạn có thể giới thiệu các chức năng của SmashFlow không?",
    icon: HelpCircle,
  },
];

const createWelcomeMessage = () => ({
  id: "welcome",
  role: "model",
  content: `
## Xin chào! 🏸

Mình có thể hỗ trợ bạn:

- **Tìm sân:** Tìm các sân đang hoạt động.
- **Kiểm tra lịch:** Xem lịch trống theo ngày và giờ.
- **Giá thuê:** Tham khảo giá sân.

### Ví dụ bảng giá

| Khung giờ | Loại giá |
|---|---|
| 06:00 - 16:00 | Giá thường |
| 16:00 - 22:00 | Giá cao điểm |

Bạn có thể xem thêm hướng dẫn trong tài liệu.
`,
  includeInHistory: false,
});

function createMessage(role, content, extra = {}) {
  return {
    id: `${Date.now()}-${Math.random()}`,
    role,
    content,
    ...extra,
  };
}

function getErrorMessage(error) {
  const status = error.response?.status;

  if (status === 429) {
    return error.response?.data?.message || "Bạn đã đạt giới hạn chat. Vui lòng thử lại sau.";
  }

  if (status === 401) {
    return "Phiên đăng nhập không còn hợp lệ. Bạn vui lòng đăng nhập lại nhé.";
  }

  if (status === 403) {
    return "Tài khoản hiện tại không có quyền sử dụng trợ lý AI.";
  }

  if (status === 400) {
    return (
      error.response?.data?.message ||
      "Yêu cầu chưa hợp lệ. Bạn vui lòng thử lại nhé."
    );
  }

  if ([502, 503, 504].includes(status)) {
    return "Dịch vụ AI hiện đang tạm thời không khả dụng. Bạn vui lòng thử lại sau nhé.";
  }

  if (status >= 500) {
    return "Máy chủ đang gặp sự cố. Bạn vui lòng thử lại sau nhé.";
  }

  if (!error.response) {
    return "Không thể kết nối đến máy chủ. Bạn hãy kiểm tra kết nối mạng nhé.";
  }

  return "Đã xảy ra lỗi khi gửi tin nhắn. Bạn vui lòng thử lại nhé.";
}

export default function ChatbotWindow({ isOpen, onClose }) {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [draft, setDraft] = useState(() => loadChatbotDraft(user?.id));
  const [support, setSupport] = useState(null);
  const [preview, setPreview] = useState(null);
  const [messages, setMessages] = useState([createWelcomeMessage()]);

  const [input, setInput] = useState("");
  const [isSending, setIsSending] = useState(false);

  const active = useRef(true);
  useEffect(() => {
    active.current = true;
    const resetDraft = () => { setDraft(null); setPreview(null); };
    window.addEventListener("chatbot:draft-cleared", resetDraft);
    return () => {
      active.current = false;
      window.removeEventListener("chatbot:draft-cleared", resetDraft);
    };
  }, []);
  const messagesEndRef = useRef(null);
  const textareaRef = useRef(null);

  // Tự động cuộn đến tin nhắn mới nhất.
  useEffect(() => {
    if (isOpen) {
      messagesEndRef.current?.scrollIntoView({
        behavior: "smooth",
        block: "end",
      });
    }
  }, [messages, isSending, isOpen]);

  // Focus ô nhập khi mở chatbot.
  useEffect(() => {
    if (isOpen) {
      textareaRef.current?.focus();
    }
  }, [isOpen]);

  // Bắt đầu cuộc trò chuyện mới.
  const resetConversation = () => {
    if (isSending) return;

    clearChatbotDrafts(); setDraft(null); setPreview(null); setSupport(null);
    setMessages([createWelcomeMessage()]);
    setInput("");
  };

  /**
   * Gửi tin nhắn.
   *
   * retryUserMessageId được truyền khi người dùng
   * nhấn nút thử lại một tin nhắn đã gửi thất bại.
   */
  const sendMessage = async (
    rawMessage,
    { retryUserMessageId = null, action = null, courtId = null, bookingDraft = draft } = {},
  ) => {
    const message = rawMessage.trim();

    if (!message || isSending) return;

    // Tạo tin nhắn mới nếu đây không phải thao tác retry.
    const userMessage = retryUserMessageId
      ? null
      : createMessage("user", message);

    const userMessageId = retryUserMessageId || userMessage.id;

    // Loại bỏ tin nhắn lỗi, tin nhắn chưa gửi thành công
    // và tin nhắn đang được retry khỏi history.
    const history = messages
      .filter(
        (item) =>
          item.id !== retryUserMessageId &&
          item.includeInHistory !== false &&
          !item.isError &&
          !item.deliveryFailed &&
          ["user", "model"].includes(item.role),
      )
      .slice(-10)
      .map((item) => ({
        role: item.role,
        content: item.content.slice(-2000),
      }));

    // Chỉ thêm tin nhắn user mới một lần.
    if (userMessage) {
      setMessages((previous) => [...previous, userMessage]);
    }

    setInput("");
    setIsSending(true);

    try {
      const response = await chatbotApi.sendMessage({
        message,
        history, bookingDraft, action, courtId,
      });

      if (!active.current) return;
      const reply = response?.reply?.trim();

      if (!reply) {
        throw new Error("Chatbot không trả về nội dung.");
      }

      setSupport(response.supportHandoff || null);
      setDraft(response.bookingDraft || null);
      setPreview(response.bookingPreview || null);
      if (action === "CANCEL") clearChatbotDrafts();
      else saveChatbotDraft(user?.id, response.bookingDraft);
      // Lấy danh sách sân từ backend.
      const courts = Array.isArray(response?.courts) ? response.courts : [];

      // Lưu câu trả lời và danh sách sân trong cùng một message.
      setMessages((previous) => [
        ...previous,
        createMessage("model", reply, {
          courts,
        }),
      ]);
    } catch (error) {
      if (!active.current) return;
      console.error("Chatbot send message error:", error);
      if (error.response?.status !== 429) {
        try { setSupport(await chatbotApi.getSupport()); } catch { setSupport({ status: "UNAVAILABLE" }); }
      }

      setMessages((previous) => [
        ...previous.map((item) =>
          item.id === userMessageId ? { ...item, deliveryFailed: true } : item,
        ),
        createMessage("model", getErrorMessage(error), {
          isError: true,
          includeInHistory: false,
          retryText: message,
          retryUserMessageId: userMessageId,
          retryOptions: { action, courtId, bookingDraft },
        }),
      ]);
    } finally {
      setIsSending(false);
    }
  };

  // Xử lý submit từ ô nhập.
  const handleSendMessage = (event) => {
    event.preventDefault();
    sendMessage(input);
  };

  // Enter để gửi, Shift + Enter để xuống dòng.
  const handleKeyDown = (event) => {
    if (
      event.key === "Enter" &&
      !event.shiftKey &&
      !event.nativeEvent.isComposing
    ) {
      event.preventDefault();
      sendMessage(input);
    }
  };

  if (!isOpen) return null;

  return (
    <section
      id="smashflow-chatbot-window"
      aria-label="SmashFlow AI Assistant"
      className="fixed bottom-24 right-4 z-[60] flex h-[min(620px,calc(100dvh-8rem))] w-[calc(100vw-2rem)] max-w-[400px] flex-col overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-2xl sm:right-7"
    >
      {/* HEADER */}
      <header className="flex shrink-0 items-center justify-between bg-[#00C475] px-4 py-3.5 text-white">
        <div className="flex min-w-0 items-center gap-3">
          <div className="grid h-10 w-10 shrink-0 place-items-center rounded-full bg-white/20">
            <Bot size={24} />
          </div>

          <div className="min-w-0">
            <h2 className="truncate text-sm font-bold">
              SmashFlow AI Assistant
            </h2>

            <p className="text-xs text-white/85">Trợ lý đặt sân cầu lông</p>
          </div>
        </div>

        <div className="flex shrink-0 items-center gap-1">
          <button
            type="button"
            onClick={resetConversation}
            disabled={isSending}
            title="Cuộc trò chuyện mới"
            aria-label="Bắt đầu cuộc trò chuyện mới"
            className="grid h-9 w-9 place-items-center rounded-full transition hover:bg-white/20 disabled:opacity-50"
          >
            <RotateCcw size={18} />
          </button>

          <button
            type="button"
            onClick={onClose}
            title="Đóng chatbot"
            aria-label="Đóng chatbot"
            className="grid h-9 w-9 place-items-center rounded-full transition hover:bg-white/20"
          >
            <X size={21} />
          </button>
        </div>
      </header>

      {/* INTRO */}
      <div className="flex shrink-0 items-center gap-2 border-b border-emerald-100 bg-emerald-50 px-4 py-2.5">
        <Sparkles size={15} className="text-emerald-600" />

        <p className="text-xs text-emerald-800">
          Hỏi đáp và tìm sân nhanh chóng cùng AI.
        </p>
      </div>

      {/* MESSAGES */}
      <div
        className="flex-1 space-y-4 overflow-y-auto bg-slate-50 px-3 py-4 sm:px-4"
        aria-live="polite"
        aria-relevant="additions"
      >
        {messages.map((item) => {
          const isUser = item.role === "user";

          return (
            <div
              key={item.id}
              className={`flex items-end gap-2 ${
                isUser ? "justify-end" : "justify-start"
              }`}
            >
              {!isUser && (
                <div className="grid h-8 w-8 shrink-0 place-items-center rounded-full bg-emerald-100 text-emerald-700">
                  <Bot size={18} />
                </div>
              )}

              <div className="max-w-[85%]">
                <div
                  className={`min-w-0 max-w-full break-words rounded-2xl px-3.5 py-2.5 text-sm leading-relaxed ${
                    isUser ? "whitespace-pre-wrap" : ""
                  } ${
                    isUser
                      ? "rounded-br-sm bg-[#00C475] text-white"
                      : item.isError
                        ? "rounded-bl-sm border border-rose-100 bg-rose-50 text-rose-700"
                        : "rounded-bl-sm border border-slate-100 bg-white text-slate-700 shadow-sm"
                  }`}
                >
                  {isUser || item.isError ? (
                    item.content
                  ) : (
                    <ChatbotMessage content={item.content} />
                  )}

                  {isUser && item.deliveryFailed && (
                    <p className="mt-1 text-[10px] text-white/80">
                      Chưa gửi được
                    </p>
                  )}
                </div>

                {/* COURT CARDS */}
                {!isUser &&
                  Array.isArray(item.courts) &&
                  item.courts.length > 0 && (
                    <div className="mt-3 grid w-full gap-3">
                      {item.courts.map((court) => (
                        <ChatbotCourtCard key={court.id} court={court} disabled={isSending}
                          onSelect={(selected) => sendMessage(`Tôi chọn ${selected.name}.`, {
                            action: "SELECT_COURT", courtId: selected.id,
                            bookingDraft: draft?.type === "RECURRING" ? draft : selected.date ? { type: "SINGLE", bookingDate: selected.date, startTime: selected.startTime, endTime: selected.endTime } : draft,
                          })} />
                      ))}
                    </div>
                  )}

                {/* NÚT THỬ LẠI */}
                {item.isError && item.retryText && (
                  <button
                    type="button"
                    disabled={isSending}
                    onClick={() =>
                      sendMessage(item.retryText, {
                        ...item.retryOptions,
                        retryUserMessageId: item.retryUserMessageId,
                      })
                    }
                    className="mt-2 inline-flex items-center gap-1.5 rounded-lg border border-rose-200 bg-white px-3 py-1.5 text-xs font-medium text-rose-600 transition hover:bg-rose-50 disabled:opacity-50"
                  >
                    <RotateCcw size={13} />
                    Thử lại
                  </button>
                )}
              </div>
            </div>
          );
        })}

        {/* CÂU HỎI GỢI Ý */}
        {messages.length === 1 && !isSending && (
          <div className="ml-10 space-y-2">
            <p className="text-xs font-semibold text-slate-500">
              Bạn có thể hỏi mình:
            </p>

            <div className="flex flex-col gap-2">
              {QUICK_PROMPTS.map((prompt) => {
                const Icon = prompt.icon;

                return (
                  <button
                    key={prompt.label}
                    type="button"
                    onClick={() => sendMessage(prompt.message)}
                    className="flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-left text-xs font-medium text-slate-600 transition hover:border-emerald-300 hover:bg-emerald-50 hover:text-emerald-700"
                  >
                    <Icon size={15} className="shrink-0 text-emerald-600" />

                    {prompt.label}
                  </button>
                );
              })}
            </div>
          </div>
        )}

        {/* AI TYPING */}
        {isSending && (
          <div className="flex items-end gap-2">
            <div className="grid h-8 w-8 shrink-0 place-items-center rounded-full bg-emerald-100 text-emerald-700">
              <Bot size={18} />
            </div>

            <div className="flex items-center gap-2 rounded-2xl rounded-bl-sm border border-slate-100 bg-white px-4 py-3 text-slate-500 shadow-sm">
              <LoaderCircle
                size={16}
                className="animate-spin text-emerald-600"
              />

              <span className="text-xs">SmashFlow AI đang trả lời...</span>
            </div>
          </div>
        )}

        <div ref={messagesEndRef} />
      </div>

      {support && (
        <div className="border-t bg-amber-50 p-3 text-xs" aria-label="Liên hệ nhân viên">
          <strong>Hỗ trợ nhân viên</strong>
          {support.email && <a className="ml-3 underline" href={`mailto:${support.email}`}>Email: {support.email}</a>}
          {support.phone && <a className="ml-3 underline" href={`tel:${support.phone}`}>Gọi: {support.phone}</a>}
          {!support.email && !support.phone && <p>Chưa có thông tin liên hệ chính thức. Vui lòng thử lại sau.</p>}
        </div>
      )}
      {draft && (
        <div className="max-h-48 overflow-y-auto border-t bg-emerald-50 p-3 text-xs text-emerald-900" aria-label="Thông tin đặt sân">
          <strong>Thông tin đặt sân</strong>
          <p>Sân: {preview?.details?.name || draft.courtId || "Chưa chọn"}</p>
          <p>{draft.type === "RECURRING" ? `${draft.startDate || "?"} đến ${draft.endDate || "?"} (${(draft.daysOfWeek || []).map(d => DAY_LABELS[d]).join(", ")})` : draft.bookingDate} · {draft.startTime || "?"}–{draft.endTime || "?"}</p>
          {draft.type === "RECURRING" && preview?.details?.totalSessions != null && <p>{preview.details.totalSessions} buổi · Chiết khấu {preview.details.discountPercent}%</p>}
          {preview?.details?.conflicts?.map(c => <p key={c.date} className="text-red-700">Trùng: {c.date} · {c.startTime}–{c.endTime}</p>)}
          <p>{preview?.message || "Tiếp tục bổ sung thông tin trong chat."}</p>
          {preview?.details?.totalPrice != null && <p>Giá tham khảo: {Number(preview.details.totalPrice).toLocaleString("vi-VN")}đ</p>}
          {(preview?.status === "READY" || (draft.type === "RECURRING" && preview?.status === "CONFLICT")) && <button type="button" disabled={isSending} className="mt-2 rounded bg-emerald-600 px-3 py-2 text-white"
            onClick={() => { saveChatbotDraft(user?.id, draft); navigate(draft.type === "RECURRING" ? "/customer/recurring-bookings" : `/customer/courts/${draft.courtId}`, { state: draftNavigationState(user?.id, draft) }); onClose(); }}>
            {draft.type === "RECURRING" ? (preview?.status === "CONFLICT" ? "Mở form chỉnh lịch" : "Tiếp tục đặt gói") : "Tiếp tục đặt sân"}
          </button>}
          <button type="button" disabled={isSending} className="ml-3 underline" onClick={() => sendMessage("Hủy thông tin đặt sân", { action: "CANCEL" })}>Hủy bản nháp</button>
        </div>
      )}
      <button type="button" disabled={isSending} className="border-t px-3 py-1 text-xs text-emerald-700 underline"
        onClick={() => sendMessage("Tôi muốn liên hệ nhân viên", { action: "SUPPORT" })}>Liên hệ nhân viên</button>
      {/* INPUT */}
      <form
        onSubmit={handleSendMessage}
        className="shrink-0 border-t border-slate-200 bg-white p-3"
      >
        <div className="flex items-end gap-2 rounded-2xl border border-slate-200 bg-slate-50 px-3 py-2 transition focus-within:border-emerald-400 focus-within:ring-2 focus-within:ring-emerald-100">
          <textarea
            ref={textareaRef}
            value={input}
            onChange={(event) => setInput(event.target.value)}
            onKeyDown={handleKeyDown}
            maxLength={2000}
            rows={1}
            placeholder="Nhập tin nhắn..."
            aria-label="Nội dung tin nhắn"
            disabled={isSending}
            className="max-h-24 min-h-9 flex-1 resize-none bg-transparent py-2 text-sm text-slate-700 outline-none placeholder:text-slate-400 disabled:cursor-not-allowed"
          />

          <button
            type="submit"
            disabled={!input.trim() || isSending}
            aria-label="Gửi tin nhắn"
            className="grid h-9 w-9 shrink-0 place-items-center rounded-xl bg-[#00C475] text-white transition hover:bg-[#00AD68] disabled:cursor-not-allowed disabled:bg-slate-300"
          >
            {isSending ? (
              <LoaderCircle size={18} className="animate-spin" />
            ) : (
              <Send size={17} />
            )}
          </button>
        </div>

        <p className="mt-2 text-center text-[10px] text-slate-400">
          AI có thể mắc sai sót. Vui lòng kiểm tra thông tin trước khi đặt sân.
        </p>
      </form>
    </section>
  );
}
