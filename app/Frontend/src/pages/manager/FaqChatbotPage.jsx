
import { useEffect, useRef, useState } from "react";
import {
  Archive,
  BookOpen,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  FileEdit,
  MessageCircleQuestion,
  Pencil,
  Plus,
  Search,
  Trash2,
  X,
} from "lucide-react";

import { faqApi } from "../../api/faqApi.js";
import "./FaqChatbotPage.css";

const CATEGORIES = [
  { value: "GENERAL", label: "Thông tin chung" },
  { value: "ACCOUNT", label: "Tài khoản" },
  { value: "COURT", label: "Sân cầu lông" },
  { value: "BOOKING", label: "Đặt sân" },
  { value: "PAYMENT", label: "Thanh toán" },
  { value: "RECURRING_BOOKING", label: "Đặt sân định kỳ" },
  { value: "SERVICE", label: "Dịch vụ" },
  { value: "CHATBOT", label: "Trợ lý AI" },
];

const CATEGORY_LABELS = Object.fromEntries(
  CATEGORIES.map((item) => [item.value, item.label]),
);

const STATUS_LABELS = {
  DRAFT: "Bản nháp",
  PUBLISHED: "Đã xuất bản",
  ARCHIVED: "Đã lưu trữ",
};

const EMPTY_FORM = {
  question: "",
  answer: "",
  category: "GENERAL",
  keywords: "",
};

const PAGE_SIZE = 10;

function formatDateTime(value) {
  if (!value) return "—";

  const date = new Date(value);

  if (Number.isNaN(date.getTime())) {
    return value;
  }

  return new Intl.DateTimeFormat("vi-VN", {
    dateStyle: "short",
    timeStyle: "short",
  }).format(date);
}

function getCategoryLabel(category) {
  return CATEGORY_LABELS[category] ?? category ?? "Chưa phân loại";
}

function getStatusClass(status) {
  return `faq-status faq-status--${String(status).toLowerCase()}`;
}

export default function FaqChatbotPage() {
  const dialogRef = useRef(null);

  const [faqs, setFaqs] = useState([]);
  const [statistics, setStatistics] = useState(null);

  const [keywordInput, setKeywordInput] = useState("");
  const [keyword, setKeyword] = useState("");
  const [categoryFilter, setCategoryFilter] = useState("");
  const [statusFilter, setStatusFilter] = useState("");

  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);

  const [isLoading, setIsLoading] = useState(true);
  const [isPending, setIsPending] = useState(false);

  const [requestError, setRequestError] = useState("");
  const [statisticsError, setStatisticsError] = useState("");
  const [notice, setNotice] = useState("");

  const [editingFaq, setEditingFaq] = useState(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [formError, setFormError] = useState("");

  // Dùng để tải lại danh sách và thống kê sau thao tác CRUD.
  const [refreshKey, setRefreshKey] = useState(0);

  /**
   * Load FAQ list.
   * Mỗi lần thay đổi filter hoặc page sẽ gọi lại API.
   */
  useEffect(() => {
    let active = true;

    const loadFaqs = async () => {
      setIsLoading(true);
      setRequestError("");

      try {
        const result = await faqApi.getFaqs({
          keyword,
          category: categoryFilter,
          status: statusFilter,
          page,
          size: PAGE_SIZE,
          sortBy: "updatedAt",
          direction: "DESC",
        });

        if (!active) return;

        setFaqs(result.content ?? []);
        setTotalPages(result.totalPages ?? 0);
        setTotalElements(result.totalElements ?? 0);

        // Nếu xóa phần tử cuối cùng của một trang,
        // chuyển về trang trước để tránh màn hình trống.
        if (
          page > 0
          && (result.content ?? []).length === 0
          && result.totalPages <= page
        ) {
          setPage(page - 1);
        }
      } catch (error) {
        if (active) {
          setRequestError(error.message);
        }
      } finally {
        if (active) {
          setIsLoading(false);
        }
      }
    };

    loadFaqs();

    return () => {
      active = false;
    };
  }, [keyword, categoryFilter, statusFilter, page, refreshKey]);

  /**
   * Load statistics riêng với FAQ list.
   * Nếu thống kê lỗi, bảng FAQ vẫn hoạt động bình thường.
   */
  useEffect(() => {
    let active = true;

    const loadStatistics = async () => {
      setStatisticsError("");

      try {
        const result = await faqApi.getStatistics();

        if (active) {
          setStatistics(result);
        }
      } catch (error) {
        if (active) {
          setStatisticsError(error.message);
        }
      }
    };

    loadStatistics();

    return () => {
      active = false;
    };
  }, [refreshKey]);

  /**
   * Áp dụng từ khóa tìm kiếm.
   */
  const handleSearch = (event) => {
    event.preventDefault();

    setKeyword(keywordInput.trim());
    setPage(0);
    setNotice("");
  };

  /**
   * Mở dialog tạo mới.
   */
  const openCreateForm = () => {
    setEditingFaq(null);
    setForm(EMPTY_FORM);
    setFormError("");
    setNotice("");

    dialogRef.current?.showModal();
  };

  /**
   * Mở dialog chỉnh sửa.
   */
  const openEditForm = (faq) => {
    setEditingFaq(faq);

    setForm({
      question: faq.question ?? "",
      answer: faq.answer ?? "",
      category: faq.category ?? "GENERAL",
      keywords: faq.keywords ?? "",
    });

    setFormError("");
    setNotice("");

    dialogRef.current?.showModal();
  };

  /**
   * Cập nhật giá trị form.
   */
  const updateForm = (field, value) => {
    setForm((current) => ({
      ...current,
      [field]: value,
    }));

    setFormError("");
  };

  /**
   * Tạo mới hoặc cập nhật FAQ.
   */
  const handleSaveFaq = async (event) => {
    event.preventDefault();

    if (isPending) return;

    const question = form.question.trim();
    const answer = form.answer.trim();

    if (!question) {
      setFormError("Vui lòng nhập câu hỏi.");
      return;
    }

    if (question.length > 500) {
      setFormError("Câu hỏi không được vượt quá 500 ký tự.");
      return;
    }

    if (!answer) {
      setFormError("Vui lòng nhập câu trả lời.");
      return;
    }

    if (answer.length > 10000) {
      setFormError("Câu trả lời không được vượt quá 10000 ký tự.");
      return;
    }

    if (!form.category) {
      setFormError("Vui lòng chọn danh mục FAQ.");
      return;
    }

    setIsPending(true);
    setFormError("");
    setNotice("");

    const payload = {
      question,
      answer,
      category: form.category,
      keywords: form.keywords.trim(),
    };

    try {
      if (editingFaq) {
        await faqApi.updateFaq(editingFaq.id, payload);
        setNotice("Đã cập nhật nội dung FAQ.");
      } else {
        await faqApi.createFaq(payload);
        setNotice("Đã tạo FAQ mới ở trạng thái bản nháp.");
      }

      dialogRef.current?.close();

      // Quay về trang đầu để dễ nhìn thấy FAQ vừa tạo.
      setPage(0);
      setRefreshKey((value) => value + 1);
    } catch (error) {
      setFormError(error.message);
    } finally {
      setIsPending(false);
    }
  };

  /**
   * Chuyển trạng thái FAQ.
   *
   * DRAFT -> PUBLISHED
   * PUBLISHED -> ARCHIVED
   * ARCHIVED -> DRAFT
   */
  const handleStatusChange = async (faq) => {
    if (isPending) return;

    let nextStatus;
    let confirmation;

    switch (faq.status) {
      case "DRAFT":
        nextStatus = "PUBLISHED";
        confirmation = `Xuất bản FAQ "${faq.question}"?`;
        break;

      case "PUBLISHED":
        nextStatus = "ARCHIVED";
        confirmation = `Lưu trữ FAQ "${faq.question}"?`;
        break;

      case "ARCHIVED":
        nextStatus = "DRAFT";
        confirmation = `Khôi phục FAQ "${faq.question}" về bản nháp?`;
        break;

      default:
        return;
    }

    if (!window.confirm(confirmation)) return;

    setIsPending(true);
    setRequestError("");
    setNotice("");

    try {
      await faqApi.updateFaqStatus(faq.id, nextStatus);

      const nextLabel = STATUS_LABELS[nextStatus];

      setNotice(`Đã chuyển FAQ sang trạng thái "${nextLabel}".`);
      setRefreshKey((value) => value + 1);
    } catch (error) {
      setRequestError(error.message);
    } finally {
      setIsPending(false);
    }
  };

  /**
   * Xóa vật lý FAQ.
   */
  const handleDeleteFaq = async (faq) => {
    if (isPending) return;

    const confirmed = window.confirm(
      `Bạn có chắc chắn muốn xóa FAQ "${faq.question}"? Thao tác này không thể hoàn tác.`,
    );

    if (!confirmed) return;

    setIsPending(true);
    setRequestError("");
    setNotice("");

    try {
      await faqApi.deleteFaq(faq.id);

      setNotice("Đã xóa FAQ.");
      setRefreshKey((value) => value + 1);
    } catch (error) {
      setRequestError(error.message);
    } finally {
      setIsPending(false);
    }
  };

  const closeDialog = () => {
    if (isPending) return;
    dialogRef.current?.close();
  };

  return (
    <section className="faq-page" aria-labelledby="faq-page-title">
      {/* Page header */}
      <header className="faq-page-header">
        <div>
          <div className="faq-heading-icon">
            <MessageCircleQuestion size={23} aria-hidden="true" />
          </div>

          <h1 id="faq-page-title" className="faq-page-title">
            Quản lý FAQ Chatbot
          </h1>

          <p className="faq-page-description">
            Quản lý câu hỏi và kiến thức được sử dụng bởi SmashFlow AI Assistant.
          </p>
        </div>

        <button
          type="button"
          className="faq-primary-button"
          onClick={openCreateForm}
          disabled={isPending}
        >
          <Plus size={19} aria-hidden="true" />
          Thêm FAQ
        </button>
      </header>

      {/* Notifications */}
      {notice && (
        <div className="faq-alert faq-alert--success" role="status">
          <CheckCircle2 size={18} aria-hidden="true" />
          {notice}
          <button
            type="button"
            aria-label="Đóng thông báo"
            onClick={() => setNotice("")}
          >
            <X size={16} />
          </button>
        </div>
      )}

      {requestError && (
        <div className="faq-alert faq-alert--error" role="alert">
          <span>{requestError}</span>
          <button
            type="button"
            onClick={() => setRefreshKey((value) => value + 1)}
          >
            Thử lại
          </button>
        </div>
      )}

      {/* Statistics */}
      <section className="faq-statistics" aria-label="Thống kê FAQ">
        <StatisticCard
          icon={<BookOpen size={20} />}
          label="Tổng FAQ"
          value={statistics?.total}
          variant="total"
        />

        <StatisticCard
          icon={<CheckCircle2 size={20} />}
          label="Đã xuất bản"
          value={statistics?.published}
          variant="published"
        />

        <StatisticCard
          icon={<FileEdit size={20} />}
          label="Bản nháp"
          value={statistics?.draft}
          variant="draft"
        />

        <StatisticCard
          icon={<Archive size={20} />}
          label="Đã lưu trữ"
          value={statistics?.archived}
          variant="archived"
        />
      </section>

      {statisticsError && (
        <p className="faq-muted-message" role="status">
          Không thể tải thống kê: {statisticsError}
        </p>
      )}

      {/* Search and filters */}
      <section className="faq-toolbar" aria-label="Tìm kiếm và lọc FAQ">
        <form className="faq-search-form" onSubmit={handleSearch}>
          <Search size={19} aria-hidden="true" />

          <input
            type="search"
            placeholder="Tìm câu hỏi, câu trả lời hoặc từ khóa..."
            value={keywordInput}
            onChange={(event) => setKeywordInput(event.target.value)}
            aria-label="Tìm kiếm FAQ"
          />

          <button type="submit" disabled={isLoading}>
            Tìm kiếm
          </button>
        </form>

        <div className="faq-filter-group">
          <label className="faq-filter-field">
            <span>Danh mục</span>
            <select
              value={categoryFilter}
              onChange={(event) => {
                setCategoryFilter(event.target.value);
                setPage(0);
              }}
              aria-label="Lọc theo danh mục"
            >
              <option value="">Tất cả danh mục</option>
              {CATEGORIES.map((item) => (
                <option key={item.value} value={item.value}>
                  {item.label}
                </option>
              ))}
            </select>
          </label>

          <label className="faq-filter-field">
            <span>Trạng thái</span>
            <select
              value={statusFilter}
              onChange={(event) => {
                setStatusFilter(event.target.value);
                setPage(0);
              }}
              aria-label="Lọc theo trạng thái"
            >
              <option value="">Tất cả trạng thái</option>
              <option value="DRAFT">Bản nháp</option>
              <option value="PUBLISHED">Đã xuất bản</option>
              <option value="ARCHIVED">Đã lưu trữ</option>
            </select>
          </label>
        </div>
      </section>

      {/* FAQ table */}
      <div className="faq-table-heading">
        <div>
          <h2>Danh sách câu hỏi</h2>
          <p>
            {isLoading
              ? "Đang cập nhật dữ liệu..."
              : `${totalElements} câu hỏi được tìm thấy`}
          </p>
        </div>

        <span className="faq-page-size">
          {PAGE_SIZE} mục / trang
        </span>
      </div>

      <div className="faq-table-wrapper">
        <table className="faq-table">
          <thead>
            <tr>
              <th scope="col">Câu hỏi</th>
              <th scope="col">Danh mục</th>
              <th scope="col">Từ khóa</th>
              <th scope="col">Trạng thái</th>
              <th scope="col">Cập nhật</th>
              <th scope="col">
                <span className="faq-visually-hidden">Thao tác</span>
              </th>
            </tr>
          </thead>

          <tbody>
            {isLoading && (
              <tr>
                <td colSpan={6} className="faq-table-message">
                  Đang tải danh sách FAQ...
                </td>
              </tr>
            )}

            {!isLoading && !requestError && faqs.length === 0 && (
              <tr>
                <td colSpan={6} className="faq-table-message">
                  <div className="faq-empty-state">
                    <MessageCircleQuestion size={34} aria-hidden="true" />
                    <strong>Chưa có FAQ phù hợp</strong>
                    <span>
                      Hãy thêm câu hỏi đầu tiên hoặc thay đổi bộ lọc.
                    </span>
                    <button type="button" onClick={openCreateForm}>
                      <Plus size={17} />
                      Thêm FAQ
                    </button>
                  </div>
                </td>
              </tr>
            )}

            {!isLoading && faqs.map((faq) => (
              <tr key={faq.id}>
                <td className="faq-question-cell">
                  <strong>{faq.question}</strong>
                  <span>{faq.answer}</span>
                </td>

                <td>
                  <span className="faq-category-label">
                    {getCategoryLabel(faq.category)}
                  </span>
                </td>

                <td className="faq-keywords-cell">
                  {faq.keywords || "—"}
                </td>

                <td>
                  <span className={getStatusClass(faq.status)}>
                    <span className="faq-status-dot" />
                    {STATUS_LABELS[faq.status] ?? faq.status}
                  </span>
                </td>

                <td className="faq-date-cell">
                  {formatDateTime(faq.updatedAt)}
                </td>

                <td>
                  <div className="faq-row-actions">
                    <button
                      type="button"
                      className="faq-icon-button"
                      title="Chỉnh sửa FAQ"
                      aria-label={`Chỉnh sửa FAQ ${faq.question}`}
                      disabled={isPending}
                      onClick={() => openEditForm(faq)}
                    >
                      <Pencil size={16} aria-hidden="true" />
                    </button>

                    <button
                      type="button"
                      className="faq-icon-button"
                      title={
                        faq.status === "DRAFT"
                          ? "Xuất bản"
                          : faq.status === "PUBLISHED"
                            ? "Lưu trữ"
                            : "Khôi phục"
                      }
                      aria-label={`Thay đổi trạng thái FAQ ${faq.question}`}
                      disabled={isPending}
                      onClick={() => handleStatusChange(faq)}
                    >
                      {faq.status === "DRAFT" ? (
                        <CheckCircle2 size={16} aria-hidden="true" />
                      ) : faq.status === "PUBLISHED" ? (
                        <Archive size={16} aria-hidden="true" />
                      ) : (
                        <BookOpen size={16} aria-hidden="true" />
                      )}
                    </button>

                    <button
                      type="button"
                      className="faq-icon-button faq-icon-button--danger"
                      title="Xóa FAQ"
                      aria-label={`Xóa FAQ ${faq.question}`}
                      disabled={isPending}
                      onClick={() => handleDeleteFaq(faq)}
                    >
                      <Trash2 size={16} aria-hidden="true" />
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {/* Pagination */}
      {!isLoading && totalPages > 0 && (
        <footer className="faq-pagination">
          <span>
            Trang {page + 1} / {totalPages}
          </span>

          <div>
            <button
              type="button"
              disabled={page <= 0 || isPending}
              onClick={() => setPage((current) => Math.max(0, current - 1))}
              aria-label="Trang trước"
            >
              <ChevronLeft size={19} />
              Trước
            </button>

            <button
              type="button"
              disabled={page >= totalPages - 1 || isPending}
              onClick={() => setPage((current) => current + 1)}
              aria-label="Trang sau"
            >
              Sau
              <ChevronRight size={19} />
            </button>
          </div>
        </footer>
      )}

      {/* Create / Edit dialog */}
      <dialog
        ref={dialogRef}
        className="faq-dialog"
        aria-labelledby="faq-dialog-title"
        onCancel={(event) => {
          if (isPending) event.preventDefault();
        }}
        onClose={() => {
          setEditingFaq(null);
          setForm(EMPTY_FORM);
          setFormError("");
        }}
      >
        <form className="faq-form" onSubmit={handleSaveFaq} noValidate>
          <header className="faq-dialog-header">
            <div>
              <h2 id="faq-dialog-title">
                {editingFaq ? "Chỉnh sửa FAQ" : "Thêm FAQ mới"}
              </h2>
              <p>
                Nội dung được tạo mới sẽ ở trạng thái bản nháp.
              </p>
            </div>

            <button
              type="button"
              className="faq-dialog-close"
              disabled={isPending}
              onClick={closeDialog}
              aria-label="Đóng biểu mẫu"
            >
              <X size={20} />
            </button>
          </header>

          <label className="faq-form-field" htmlFor="faq-question">
            <span>Câu hỏi <b>*</b></span>
            <input
              id="faq-question"
              type="text"
              maxLength={500}
              required
              autoFocus
              disabled={isPending}
              placeholder="Ví dụ: Làm thế nào để đặt sân?"
              value={form.question}
              onChange={(event) =>
                updateForm("question", event.target.value)
              }
            />
            <small>{form.question.length}/500 ký tự</small>
          </label>

          <label className="faq-form-field" htmlFor="faq-answer">
            <span>Câu trả lời <b>*</b></span>
            <textarea
              id="faq-answer"
              rows={7}
              maxLength={10000}
              required
              disabled={isPending}
              placeholder="Nhập câu trả lời chính thức cho khách hàng..."
              value={form.answer}
              onChange={(event) =>
                updateForm("answer", event.target.value)
              }
            />
            <small>{form.answer.length}/10000 ký tự</small>
          </label>

          <label className="faq-form-field" htmlFor="faq-category">
            <span>Danh mục <b>*</b></span>
            <select
              id="faq-category"
              required
              disabled={isPending}
              value={form.category}
              onChange={(event) =>
                updateForm("category", event.target.value)
              }
            >
              {CATEGORIES.map((item) => (
                <option key={item.value} value={item.value}>
                  {item.label}
                </option>
              ))}
            </select>
          </label>

          <label className="faq-form-field" htmlFor="faq-keywords">
            <span>Từ khóa liên quan</span>
            <input
              id="faq-keywords"
              type="text"
              maxLength={1000}
              disabled={isPending}
              placeholder="Ví dụ: đặt sân, booking, thuê sân"
              value={form.keywords}
              onChange={(event) =>
                updateForm("keywords", event.target.value)
              }
            />
            <small>Phân tách các từ khóa bằng dấu phẩy.</small>
          </label>

          {formError && (
            <p className="faq-form-error" role="alert">
              {formError}
            </p>
          )}

          <footer className="faq-dialog-actions">
            <button
              type="button"
              className="faq-secondary-button"
              disabled={isPending}
              onClick={closeDialog}
            >
              Hủy
            </button>

            <button
              type="submit"
              className="faq-primary-button"
              disabled={isPending}
            >
              {isPending
                ? "Đang lưu..."
                : editingFaq
                  ? "Lưu thay đổi"
                  : "Tạo bản nháp"}
            </button>
          </footer>
        </form>
      </dialog>
    </section>
  );
}

function StatisticCard({ icon, label, value, variant }) {
  return (
    <article className={`faq-stat-card faq-stat-card--${variant}`}>
      <span className="faq-stat-icon" aria-hidden="true">
        {icon}
      </span>

      <div>
        <strong>{value ?? "—"}</strong>
        <span>{label}</span>
      </div>
    </article>
  );
}
