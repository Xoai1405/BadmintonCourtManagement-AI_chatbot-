
import { Navigate, Outlet } from "react-router-dom";
import { useAuth } from "../hooks/useAuth";
import { AUTH_STATUS } from "../context/AuthContext";

export default function RoleRoute({ allowedRoles = [], allowGuest = false }) {

  const { authStatus, user } = useAuth();

  // Chờ quá trình khôi phục Session
  if (authStatus === AUTH_STATUS.INITIALIZING) {
    return <div>Đang kiểm tra phiên đăng nhập...</div>;
  }

  // Không thể xác nhận trạng thái do lỗi hệ thống
  if (authStatus === AUTH_STATUS.RESTORE_FAILED) {
    return (
      <div>
        Không thể xác nhận phiên đăng nhập.
        Vui lòng thử tải lại trang.
      </div>
    );
  }

  // Chưa đăng nhập
  if (
    authStatus !== AUTH_STATUS.AUTHENTICATED ||
    !user
  ) {
    if (allowGuest) {
      return <Outlet />;
    }
    return <Navigate to="/login" replace />;
  }

  // Kiểm tra quyền
  if (!allowedRoles.includes(user.role)) {
    return <Navigate to="/unauthorized" replace />;
  }

  return <Outlet />;
}
