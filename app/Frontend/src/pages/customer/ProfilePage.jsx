import { useEffect, useState } from "react";
import {
  LockKeyhole,
  UserRound,
  Eye,
  EyeOff,
} from "lucide-react";
import { useNavigate } from "react-router-dom";

import { useAuth } from "../../hooks/useAuth";
import { authApi } from "../../api/authApi";
import { profileApi } from "../../api/profileApi";

const PHONE_REGEX = /^(0|\+84)\d{9,10}$/;
const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export default function ProfilePage() {
  const { user, logout, updateUser } = useAuth();
  const navigate = useNavigate();

  // Form thông tin cá nhân
  const [form, setForm] = useState({
    fullName: user?.fullName || "",
    phoneNumber: user?.phoneNumber || "",
    email: user?.email || "",
  });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  // Form đổi mật khẩu
  const [passwordForm, setPasswordForm] = useState({
    currentPassword: "",
    newPassword: "",
    confirmNewPassword: "",
  });

  // Trạng thái hiện/ẩn của từng input
  const [showPassword, setShowPassword] = useState({
    currentPassword: false,
    newPassword: false,
    confirmNewPassword: false,
  });

  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState("");
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    let cancelled = false;
    profileApi
      .getProfile()
      .then((profile) => {
        if (cancelled || !profile) return;
        setForm({
          fullName: profile.fullName || "",
          phoneNumber: profile.phoneNumber || "",
          email: profile.email || "",
        });
        updateUser(profile);
      })
      .catch(() => {
        // Giữ dữ liệu đang có trong AuthContext nếu mạng chập chờn khi mở trang
      });
    return () => {
      cancelled = true;
    };
  }, [updateUser]);

  const handleFieldChange = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }));
    setError("");
    setSuccess("");
  };

  const handleSaveProfile = async (event) => {
    event.preventDefault();
    if (saving) return;

    const fullName = form.fullName.trim();
    const phoneNumber = form.phoneNumber.trim();
    const email = form.email.trim().toLowerCase();

    if (!fullName) {
      setError("Họ và tên không được để trống");
      return;
    }
    if (fullName.length > 100) {
      setError("Họ và tên tối đa 100 ký tự");
      return;
    }
    if (!phoneNumber) {
      setError("Số điện thoại không được để trống");
      return;
    }
    if (!PHONE_REGEX.test(phoneNumber)) {
      setError("Số điện thoại không hợp lệ");
      return;
    }
    if (!email) {
      setError("Email không được để trống");
      return;
    }
    if (!EMAIL_REGEX.test(email) || email.length > 100) {
      setError("Email không đúng định dạng");
      return;
    }

    setSaving(true);
    setError("");
    setSuccess("");
    try {
      const updated = await profileApi.updateProfile({
        fullName,
        phoneNumber,
        email,
      });
      setForm({
        fullName: updated.fullName || fullName,
        phoneNumber: updated.phoneNumber || phoneNumber,
        email: updated.email || email,
      });
      updateUser(updated);
      setSuccess("Đã cập nhật thông tin cá nhân thành công.");
    } catch (err) {
      setError(err.message || "Cập nhật thông tin cá nhân thất bại");
    } finally {
      setSaving(false);
    }
  };

  // Cập nhật input
  const handlePasswordChange = (field, value) => {
    setPasswordForm((prev) => ({
      ...prev,
      [field]: value,
    }));

    // Xóa lỗi của field khi người dùng nhập lại
    setErrors((prev) => ({
      ...prev,
      [field]: "",
    }));

    setServerError("");
  };

  // Hiện/ẩn mật khẩu
  const togglePasswordVisibility = (field) => {
    setShowPassword((prev) => ({
      ...prev,
      [field]: !prev[field],
    }));
  };

  // Kiểm tra dữ liệu trước khi gọi API
  const validatePasswordForm = () => {
    const newErrors = {};

    if (!passwordForm.currentPassword.trim()) {
      newErrors.currentPassword =
        "Vui lòng nhập mật khẩu hiện tại";
    }

    if (!passwordForm.newPassword) {
      newErrors.newPassword =
        "Vui lòng nhập mật khẩu mới";
    } else if (passwordForm.newPassword.length < 8) {
      newErrors.newPassword =
        "Mật khẩu mới phải có ít nhất 8 ký tự";
    } else if (
      passwordForm.newPassword === passwordForm.currentPassword
    ) {
      newErrors.newPassword =
        "Mật khẩu mới phải khác mật khẩu hiện tại";
    }

    if (!passwordForm.confirmNewPassword) {
      newErrors.confirmNewPassword =
        "Vui lòng xác nhận mật khẩu mới";
    } else if (
      passwordForm.confirmNewPassword !== passwordForm.newPassword
    ) {
      newErrors.confirmNewPassword =
        "Mật khẩu xác nhận không khớp";
    }

    setErrors(newErrors);

    return Object.keys(newErrors).length === 0;
  };

  // Xử lý đổi mật khẩu
  const handleChangePassword = async (e) => {
    e.preventDefault();

    if (!validatePasswordForm()) {
      return;
    }

    setLoading(true);
    setServerError("");

    try {
      // Gọi API đã có trong authApi
      await authApi.changePassword(
        passwordForm.currentPassword,
        passwordForm.newPassword
      );

      // Backend đã thu hồi toàn bộ session và xóa cookie.
      // Logout giúp xóa Access Token và User ở Frontend.
      await logout();

      // Chuyển về Login
      navigate("/login", {
        replace: true,
        state: {
          passwordChanged: true,
        },
      });
    } catch (err) {
      setServerError(
        err.message || "Đổi mật khẩu thất bại"
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-slate-50">
      <main className="mx-auto max-w-6xl px-4 py-10 sm:px-6">
        <h1 className="text-3xl font-bold text-slate-800">
          Hồ sơ của tôi
        </h1>

        <p className="mt-1 text-slate-500">
          Cập nhật thông tin cá nhân và mật khẩu
        </p>

        <div className="mt-7 grid gap-7 lg:grid-cols-2">
          {/* THÔNG TIN CÁ NHÂN */}
          <Card title="Thông tin cá nhân" icon={<UserRound size={18} />}>
            <form onSubmit={handleSaveProfile} noValidate>
              <label className="mt-4 block text-sm text-slate-600">
                Họ và tên
                <input
                  type="text"
                  maxLength={100}
                  disabled={saving}
                  value={form.fullName}
                  onChange={(e) => handleFieldChange("fullName", e.target.value)}
                  className="mt-1 w-full rounded-md border border-slate-400 px-3 py-2 text-slate-700 outline-none focus:border-emerald-500 disabled:bg-slate-100"
                />
              </label>
              <label className="mt-4 block text-sm text-slate-600">
                Số điện thoại
                <input
                  type="tel"
                  maxLength={15}
                  disabled={saving}
                  value={form.phoneNumber}
                  onChange={(e) => handleFieldChange("phoneNumber", e.target.value)}
                  className="mt-1 w-full rounded-md border border-slate-400 px-3 py-2 text-slate-700 outline-none focus:border-emerald-500 disabled:bg-slate-100"
                />
              </label>
              <label className="mt-4 block text-sm text-slate-600">
                Email
                <input
                  type="email"
                  maxLength={100}
                  disabled={saving}
                  value={form.email}
                  onChange={(e) => handleFieldChange("email", e.target.value)}
                  className="mt-1 w-full rounded-md border border-slate-400 px-3 py-2 text-slate-700 outline-none focus:border-emerald-500 disabled:bg-slate-100"
                />
              </label>
              {error && (
                <p
                  role="alert"
                  className="mt-3 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-sm text-rose-600"
                >
                  {error}
                </p>
              )}
              {success && (
                <p
                  role="status"
                  className="mt-3 rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-2 text-sm text-emerald-700"
                >
                  {success}
                </p>
              )}
              <button
                type="submit"
                disabled={saving}
                className="mt-4 w-full rounded-lg bg-emerald-500 py-3 font-semibold text-white transition hover:bg-emerald-600 disabled:cursor-not-allowed disabled:opacity-60"
              >
                {saving ? "Đang lưu..." : "Lưu thông tin"}
              </button>
            </form>
          </Card>

          {/* ĐỔI MẬT KHẨU */}
          <Card
            title="Đổi mật khẩu"
            icon={<LockKeyhole size={18} />}
            id="change-password"
          >
            <form onSubmit={handleChangePassword} noValidate>
              <PasswordField
                id="currentPassword"
                label="Mật khẩu hiện tại"
                placeholder="Nhập mật khẩu hiện tại"
                value={passwordForm.currentPassword}
                onChange={(value) =>
                  handlePasswordChange("currentPassword", value)
                }
                showPassword={showPassword.currentPassword}
                onToggle={() =>
                  togglePasswordVisibility("currentPassword")
                }
                error={errors.currentPassword}
                autoComplete="current-password"
              />

              <PasswordField
                id="newPassword"
                label="Mật khẩu mới"
                placeholder="Nhập mật khẩu mới"
                value={passwordForm.newPassword}
                onChange={(value) =>
                  handlePasswordChange("newPassword", value)
                }
                showPassword={showPassword.newPassword}
                onToggle={() =>
                  togglePasswordVisibility("newPassword")
                }
                error={errors.newPassword}
                autoComplete="new-password"
              />

              <p className="mt-3 rounded-lg bg-sky-50 p-3 text-xs text-slate-500">
                Mật khẩu phải có ít nhất 8 ký tự.
              </p>

              <PasswordField
                id="confirmNewPassword"
                label="Xác nhận mật khẩu mới"
                placeholder="Nhập lại mật khẩu mới"
                value={passwordForm.confirmNewPassword}
                onChange={(value) =>
                  handlePasswordChange("confirmNewPassword", value)
                }
                showPassword={showPassword.confirmNewPassword}
                onToggle={() =>
                  togglePasswordVisibility("confirmNewPassword")
                }
                error={errors.confirmNewPassword}
                autoComplete="new-password"
              />

              {/* Lỗi từ Backend */}
              {serverError && (
                <p
                  className="mt-3 rounded-lg bg-red-50 p-3 text-sm text-red-600"
                  role="alert"
                >
                  {serverError}
                </p>
              )}

              <button
                type="submit"
                disabled={loading}
                className="mt-4 w-full rounded-lg bg-emerald-500 py-3 font-semibold text-white transition hover:bg-emerald-600 disabled:cursor-not-allowed disabled:opacity-60"
              >
                {loading
                  ? "Đang xử lý..."
                  : "Đổi mật khẩu"}
              </button>
            </form>
          </Card>
        </div>
      </main>
    </div>
  );
}

// Card dùng chung
function Card({ title, icon, children, id }) {
  return (
    <section
      id={id}
      className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm"
    >
      <h2 className="flex items-center gap-3 text-lg font-bold text-slate-800">
        <span className="rounded-full bg-emerald-50 p-2 text-emerald-500">
          {icon}
        </span>
        {title}
      </h2>

      {children}
    </section>
  );
}

// Input mật khẩu có nút hiện/ẩn
function PasswordField({
  id,
  label,
  placeholder,
  value,
  onChange,
  showPassword,
  onToggle,
  error,
  autoComplete,
}) {
  return (
    <div className="mt-4">
      <label
        htmlFor={id}
        className="block text-sm text-slate-600"
      >
        {label}
      </label>

      <div className="relative mt-1">
        <input
          id={id}
          name={id}
          type={showPassword ? "text" : "password"}
          value={value}
          onChange={(e) => onChange(e.target.value)}
          placeholder={placeholder}
          autoComplete={autoComplete}
          aria-invalid={Boolean(error)}
          aria-describedby={error ? `${id}-error` : undefined}
          className={`w-full rounded-md border px-3 py-2 pr-11 text-slate-700 outline-none transition
            ${
              error
                ? "border-red-500 focus:border-red-500"
                : "border-slate-400 focus:border-emerald-500"
            }`}
        />

        <button
          type="button"
          onClick={onToggle}
          aria-label={showPassword ? "Ẩn mật khẩu" : "Hiện mật khẩu"}
          aria-pressed={showPassword}
          className="absolute inset-y-0 right-0 flex items-center px-3 text-slate-500 transition hover:text-emerald-600"
        >
          {showPassword ? (
            <EyeOff size={18} />
          ) : (
            <Eye size={18} />
          )}
        </button>
      </div>

      {error && (
        <p
          id={`${id}-error`}
          className="mt-1 text-xs text-red-600"
          role="alert"
        >
          {error}
        </p>
      )}
    </div>
  );
}
