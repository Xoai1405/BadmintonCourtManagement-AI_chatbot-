import { useEffect, useRef, useState } from "react";
import { NavLink, Outlet, useNavigate } from "react-router-dom";
import { ChevronDown, LogOut } from "lucide-react";
import "./ManagerLayout.css";
import SmashFlowLogo from "../../assets/Logo.png";
import { courtApi } from "../../api/CourtApi.js";
import { priceConfigApi } from "../../api/priceConfigApi.js";
import { businessHourApi } from "../../api/businessHourApi.js";
import { useAuth } from "../../hooks/useAuth";
import ChatbotButton from "../ChatbotButton.jsx";

// Mỗi mục có đường dẫn riêng; NavLink tự xác định mục đang mở theo URL.
const menuItems = [
  { icon: "🗄️", label: "Danh sách sân", path: "/manager/courts" },
  { icon: "💸", label: "Bảng giá", path: "/manager/prices" },
  { icon: "🏷️", label: "Chiết khấu", path: "/manager/discounts" },
  { icon: "🧃", label: "Quản lý dịch vụ", path: "/manager/services" },
  { icon: "👨‍💼", label: "Nhân viên", path: "/manager/staff" },
  { icon: "👥", label: "Khách hàng", path: "/manager/customers" },
  { icon: "📊", label: "Báo cáo", path: "/manager/reports" },
  { icon: "🤖", label: "FAQ Chatbot", path: "/manager/faq-chatbot" },
];

export default function ManagerLayout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [menuOpen, setMenuOpen] = useState(false);
  const menuRef = useRef(null);

  // Layout giữ kết quả API để sân và bảng giá dùng chung dữ liệu khi chuyển menu.
  const [courts, setCourts] = useState([]);
  const [priceConfigs, setPriceConfigs] = useState([]);
  const [businessHourConfig, setBusinessHourConfig] = useState(null);
  const [isLoading, setIsLoading] = useState(true);
  const [loadError, setLoadError] = useState("");

  const name = user?.fullName || "Quản lý";
  const initials =
    name
      .split(" ")
      .filter(Boolean)
      .slice(-2)
      .map((part) => part[0])
      .join("")
      .toUpperCase() || "QL";

  // Không cập nhật state sau khi layout unmount; hỗ trợ StrictMode.
  useEffect(() => {
    let cancelled = false;
    Promise.all([
      courtApi.getAllCourt(),
      priceConfigApi.getAll(),
      businessHourApi.get(),
    ])
      .then(([courtList, priceList, businessHours]) => {
        if (cancelled) return;
        setCourts(courtList);
        setPriceConfigs(priceList);
        setBusinessHourConfig(businessHours);
      })
      .catch((error) => { if (!cancelled) setLoadError(error.message); })
      .finally(() => { if (!cancelled) setIsLoading(false); });
    return () => { cancelled = true; };
  }, []);

  useEffect(() => {
    if (!menuOpen) return undefined;
    const handlePointerDown = (event) => {
      if (menuRef.current && !menuRef.current.contains(event.target)) {
        setMenuOpen(false);
      }
    };
    const handleKeyDown = (event) => {
      if (event.key === "Escape") setMenuOpen(false);
    };
    document.addEventListener("mousedown", handlePointerDown);
    document.addEventListener("keydown", handleKeyDown);
    return () => {
      document.removeEventListener("mousedown", handlePointerDown);
      document.removeEventListener("keydown", handleKeyDown);
    };
  }, [menuOpen]);

  const handleLogout = () => {
    setMenuOpen(false);
    void logout();
    navigate("/login", { replace: true });
  };

  return (
    <div className="admin-layout">
      <aside className="admin-sidebar">
        <div className="admin-sidebar-header">
          <img src={SmashFlowLogo} alt="SmashFlow" className="admin-logo" />
          <span className="admin-sidebar-title">Panel Quản lý</span>
        </div>

        <nav aria-label="Menu quản lý" className="admin-nav">
          {menuItems.map((item) => (
            <NavLink
              key={item.path}
              to={item.path}
              end
              className={({ isActive }) =>
                `admin-nav-item${isActive ? " admin-nav-item--active" : ""}`
              }
            >
              <span aria-hidden="true" className="admin-nav-icon">{item.icon}</span>
              <span className="admin-nav-label">{item.label}</span>
            </NavLink>
          ))}
        </nav>

        <div className="admin-sidebar-footer">
          <div className="admin-brand">
            <span className="admin-brand-smash">Smash</span>
            <span className="admin-brand-flow">Flow</span>
          </div>
          <p className="admin-user">Đăng nhập: Quản lý — {name}</p>
        </div>
      </aside>

      <div className="admin-workspace">
        <header className="admin-topbar">
          <div className="admin-account" ref={menuRef}>
            <button
              type="button"
              className="admin-account-trigger"
              aria-expanded={menuOpen}
              aria-haspopup="menu"
              onClick={() => setMenuOpen((prev) => !prev)}
            >
              <span className="admin-avatar" aria-hidden="true">{initials}</span>
              <span className="admin-account-name">{name}</span>
              <ChevronDown size={17} aria-hidden="true" />
            </button>
            {menuOpen && (
              <div className="admin-account-dropdown" role="menu" aria-label="Tài khoản quản lý">
                <div className="admin-account-dropdown-header">
                  <span className="admin-avatar admin-avatar--large" aria-hidden="true">{initials}</span>
                  <div className="admin-account-meta">
                    <p className="admin-account-dropdown-name">{name}</p>
                    <p className="admin-account-dropdown-role">Quản lý</p>
                  </div>
                </div>
                <button
                  type="button"
                  role="menuitem"
                  className="admin-logout-button"
                  onClick={handleLogout}
                >
                  <LogOut size={19} aria-hidden="true" />
                  <span>Đăng xuất</span>
                </button>
              </div>
            )}
          </div>
        </header>

        {/* Nội dung route hiện tại; trang chưa triển khai trả về null để phần này trống. */}
        <main className="admin-main">
          {isLoading ? <p role="status">Đang tải dữ liệu quản lý…</p>
            : loadError ? <p role="alert">{loadError}</p>
            : <Outlet context={{
              courts,
              setCourts,
              priceConfigs,
              setPriceConfigs,
              businessHourConfig,
              setBusinessHourConfig,
            }} />}
        </main>
      </div>
      <ChatbotButton />
    </div>
  );
}
