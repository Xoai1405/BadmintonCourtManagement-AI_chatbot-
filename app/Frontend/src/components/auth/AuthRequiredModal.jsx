import { useEffect, useRef, useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { Eye, EyeOff, Lock, X } from "lucide-react";
import { useAuth } from "../../hooks/useAuth";

export default function AuthRequiredModal({ open, onClose, onSuccess }) {
  const { login } = useAuth();
  const location = useLocation();

  const [emailOrPhoneNumber, setEmailOrPhoneNumber] = useState("");
  const [password, setPassword] = useState("");
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState("");
  const [needsVerification, setNeedsVerification] = useState(false);
  const [showPassword, setShowPassword] = useState(false);
  const [loading, setLoading] = useState(false);

  const emailOrPhoneNumberRef = useRef(null);
  const passwordRef = useRef(null);

  useEffect(() => {
    if (!open) return;

    emailOrPhoneNumberRef.current?.focus();

    const handleKeyDown = (event) => {
      if (event.key === "Escape" && !loading) {
        onClose();
      }
    };

    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [open, loading, onClose]);

  if (!open) {
    return null;
  }

  const handleEmailOrPhoneChange = (e) => {
    setEmailOrPhoneNumber(e.target.value);
    if (errors.emailOrPhoneNumber) {
      setErrors((prev) => ({ ...prev, emailOrPhoneNumber: "" }));
    }
    if (serverError) {
      setServerError("");
    }
  };

  const handlePasswordChange = (e) => {
    setPassword(e.target.value);
    if (errors.password) {
      setErrors((prev) => ({ ...prev, password: "" }));
    }
    if (serverError) {
      setServerError("");
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();

    const newErrors = {};
    const identifier = emailOrPhoneNumber.trim();

    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    const phoneRegex = /^(0\d{9,10}|\+84\d{9,10})$/;

    if (!identifier) {
      newErrors.emailOrPhoneNumber = "Vui lòng nhập email hoặc số điện thoại";
    } else if (!emailRegex.test(identifier) && !phoneRegex.test(identifier)) {
      newErrors.emailOrPhoneNumber = "Email hoặc số điện thoại không hợp lệ";
    }

    if (!password) {
      newErrors.password = "Vui lòng nhập mật khẩu";
    }

    setErrors(newErrors);

    if (newErrors.emailOrPhoneNumber) {
      emailOrPhoneNumberRef.current?.focus();
      return;
    }

    if (newErrors.password) {
      passwordRef.current?.focus();
      return;
    }

    setServerError("");
    setNeedsVerification(false);
    setLoading(true);

    try {
      const userData = await login({
        emailOrPhoneNumber: identifier,
        password,
      });
      await onSuccess(userData);
    } catch (err) {
      setServerError(err.message || "Đăng nhập thất bại, vui lòng thử lại!");
      setNeedsVerification(err.code === "EMAIL_NOT_VERIFIED");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-[80] flex items-center justify-center bg-slate-900/55 px-4 backdrop-blur-[2px]"
      onClick={(e) => {
        if (e.target === e.currentTarget && !loading) {
          onClose();
        }
      }}
      role="dialog"
      aria-modal="true"
      aria-labelledby="auth-required-modal-title"
    >
      <div className="relative w-full max-w-[420px] rounded-2xl bg-white p-7 shadow-2xl">
        <button
          type="button"
          onClick={onClose}
          disabled={loading}
          aria-label="Đóng hộp thoại đăng nhập"
          className="absolute right-4 top-4 rounded-lg p-1.5 text-slate-400 transition hover:bg-slate-100 hover:text-slate-600 disabled:opacity-50"
        >
          <X size={18} />
        </button>

        <div className="mx-auto mb-3.5 flex h-12 w-12 items-center justify-center rounded-full bg-emerald-50 text-[#00C475]">
          <Lock size={22} />
        </div>

        <h2
          id="auth-required-modal-title"
          className="text-center text-xl font-bold text-slate-800"
        >
          Cần đăng nhập để đặt sân
        </h2>

        <p className="mt-1 mb-6 text-center text-xs text-slate-500">
          Đăng nhập để đặt sân và lưu lịch sử booking của bạn
        </p>

        <form onSubmit={handleSubmit} noValidate>
          {serverError && (
            <div className="login-server-error" role="alert">
              <p className="login-server-error-text">{serverError}</p>

              {needsVerification && (
                <Link
                  to="/check-email"
                  state={{ email: emailOrPhoneNumber.trim() }}
                  className="login-server-error-action"
                >
                  Gửi lại email xác thực →
                </Link>
              )}
            </div>
          )}

          <div className="login-field">
            <label htmlFor="modal-emailOrPhoneNumber" className="login-label">
              Email hoặc số điện thoại
            </label>

            <input
              ref={emailOrPhoneNumberRef}
              id="modal-emailOrPhoneNumber"
              name="emailOrPhoneNumber"
              type="text"
              autoComplete="username"
              placeholder="name@example.com"
              value={emailOrPhoneNumber}
              onChange={handleEmailOrPhoneChange}
              aria-invalid={Boolean(errors.emailOrPhoneNumber)}
              aria-describedby={
                errors.emailOrPhoneNumber
                  ? "modal-emailOrPhoneNumber-error"
                  : undefined
              }
              className="login-input"
            />

            {errors.emailOrPhoneNumber && (
              <p
                id="modal-emailOrPhoneNumber-error"
                className="login-field-error"
              >
                {errors.emailOrPhoneNumber}
              </p>
            )}
          </div>

          <div className="login-field">
            <label htmlFor="modal-password" className="login-label">
              Mật khẩu
            </label>

            <div className="login-input-wrapper">
              <input
                ref={passwordRef}
                id="modal-password"
                name="password"
                type={showPassword ? "text" : "password"}
                autoComplete="current-password"
                placeholder="Nhập mật khẩu"
                value={password}
                onChange={handlePasswordChange}
                aria-invalid={Boolean(errors.password)}
                aria-describedby={
                  errors.password ? "modal-password-error" : undefined
                }
                className="login-input login-input-password"
              />

              <button
                type="button"
                onClick={() => setShowPassword((prev) => !prev)}
                aria-label={showPassword ? "Ẩn mật khẩu" : "Hiện mật khẩu"}
                aria-pressed={showPassword}
                className="login-password-toggle"
              >
                {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
              </button>
            </div>

            {errors.password && (
              <p id="modal-password-error" className="login-field-error">
                {errors.password}
              </p>
            )}
          </div>

          <div className="login-forgot-row">
            <Link
              to="/forgot-password"
              state={{
                email: emailOrPhoneNumber.includes("@")
                  ? emailOrPhoneNumber.trim()
                  : "",
              }}
              className="login-forgot-link"
            >
              Quên mật khẩu?
            </Link>
          </div>

          <button
            type="submit"
            disabled={loading}
            className="mt-5 flex min-h-[44px] w-full items-center justify-center rounded-lg bg-[#00C475] px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-[#00B068] disabled:opacity-60"
          >
            {loading ? "Đang đăng nhập..." : "Đăng nhập"}
          </button>

          <div className="login-divider">
            <div className="login-divider-line" />
            <span className="login-divider-text">hoặc</span>
            <div className="login-divider-line" />
          </div>

          <p className="login-register-text">
            Chưa có tài khoản?{" "}
            <Link
              to="/register"
              state={{ returnTo: location.pathname }}
              className="login-register-link"
            >
              Đăng ký ngay
            </Link>
          </p>
        </form>
      </div>
    </div>
  );
}
