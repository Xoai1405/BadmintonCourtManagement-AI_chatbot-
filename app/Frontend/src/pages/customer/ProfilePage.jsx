import { useEffect, useState } from "react";
import { LockKeyhole, UserRound } from "lucide-react";
import { useAuth } from "../../hooks/useAuth";
import { profileApi } from "../../api/profileApi";

const PHONE_REGEX = /^(0|\+84)\d{9,10}$/;
const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export default function ProfilePage() {
  const { user, updateUser } = useAuth();
  const [form, setForm] = useState({
    fullName: user?.fullName || "",
    phoneNumber: user?.phoneNumber || "",
    email: user?.email || "",
  });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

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

  return (
    <div className="min-h-screen bg-slate-50">
      <main className="mx-auto max-w-6xl px-4 py-10 sm:px-6">
        <h1 className="text-3xl font-bold text-slate-800">Hồ sơ của tôi</h1>
        <p className="mt-1 text-slate-500">
          Cập nhật thông tin cá nhân và mật khẩu
        </p>
        <div className="mt-7 grid gap-7 lg:grid-cols-2">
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
          <Card
            title="Đổi mật khẩu"
            icon={<LockKeyhole size={18} />}
            id="change-password"
          >
            <Field label="Mật khẩu hiện tại" value="********" type="password" />
            <Field label="Mật khẩu mới" value="********" type="password" />
            <p className="mt-3 rounded-lg bg-sky-50 p-3 text-xs text-slate-500">
              Mật khẩu phải có ít nhất 6 ký tự.
            </p>
            <Field
              label="Xác nhận mật khẩu mới"
              value="********"
              type="password"
            />
            <button className="mt-4 w-full rounded-lg bg-emerald-500 py-3 font-semibold text-white">
              Đổi mật khẩu
            </button>
          </Card>
        </div>
      </main>
    </div>
  );
}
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
function Field({ label, value = "", type = "text" }) {
  return (
    <label className="mt-4 block text-sm text-slate-600">
      {label}
      <input
        type={type}
        defaultValue={value}
        className="mt-1 w-full rounded-md border border-slate-400 px-3 py-2 text-slate-700 outline-none focus:border-emerald-500"
      />
    </label>
  );
}
