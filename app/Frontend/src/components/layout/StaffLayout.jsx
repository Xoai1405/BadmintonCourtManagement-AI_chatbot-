import { useEffect, useRef, useState } from "react";
import { Link, NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import { ChevronDown, LogOut } from "lucide-react";
import { useAuth } from "../../hooks/useAuth";
import { StaffBookingLookupProvider } from "../../context/StaffBookingLookupContext.jsx";
import logo from "../../assets/Logo.png";
import "./StaffLayout.css";

const ROLE_LABELS = {
  CUSTOMER: "Khách hàng",
  STAFF: "Nhân viên",
  MANAGER: "Quản lý",
};

export default function StaffLayout() {
  const { user, logout } = useAuth();
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const [menuOpen, setMenuOpen] = useState(false);
  const menuRef = useRef(null);

  const name = user?.fullName || "Nhân viên";
  const initials =
    name
      .split(" ")
      .filter(Boolean)
      .slice(-2)
      .map((part) => part[0])
      .join("")
      .toUpperCase() || "NV";

  useEffect(() => { window.scrollTo(0, 0); }, [pathname]);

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
    <div className="staff-layout">
      <header className="staff-header">
        <Link to="/staff/bookings" className="staff-brand" aria-label="SmashFlow — Panel Nhân Viên">
          <span className="staff-brand-logo"><img src={logo} alt="" /></span>
          <strong>Panel Nhân Viên</strong>
        </Link>
        <nav className="staff-navigation" aria-label="Menu nhân viên">
          <NavLink to="/staff/create-booking" className="staff-nav-link">Tạo booking</NavLink>
          <NavLink to="/staff/bookings" className="staff-nav-link">Tra cứu booking</NavLink>
        </nav>
        <div className="staff-account" ref={menuRef}>
          <button
            type="button"
            className="staff-account-trigger"
            aria-expanded={menuOpen}
            aria-haspopup="menu"
            onClick={() => setMenuOpen((prev) => !prev)}
          >
            <span className="staff-avatar" aria-hidden="true">{initials}</span>
            <span className="staff-account-name">{name}</span>
            <ChevronDown size={17} aria-hidden="true" />
          </button>
          {menuOpen && (
            <div className="staff-account-dropdown" role="menu" aria-label="Tài khoản nhân viên">
              <div className="staff-account-dropdown-header">
                <span className="staff-avatar staff-avatar--large" aria-hidden="true">{initials}</span>
                <div className="staff-account-meta">
                  <p className="staff-account-dropdown-name">{name}</p>
                  <p className="staff-account-dropdown-role">{ROLE_LABELS[user?.role] || "Nhân viên"}</p>
                </div>
              </div>
              <button
                type="button"
                role="menuitem"
                className="staff-logout-button"
                onClick={handleLogout}
              >
                <LogOut size={19} aria-hidden="true" />
                <span>Đăng xuất</span>
              </button>
            </div>
          )}
        </div>
      </header>
      <main className="staff-main"><StaffBookingLookupProvider><Outlet /></StaffBookingLookupProvider></main>
    </div>
  );
}
