import { createContext, useContext, useState } from "react";

const StaffBookingLookupContext = createContext(null);

const todayInVietnam = () => {
  const parts = Object.fromEntries(new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Ho_Chi_Minh", year: "numeric", month: "2-digit", day: "2-digit",
  }).formatToParts(new Date()).map(({ type, value }) => [type, value]));
  return `${parts.year}-${parts.month}-${parts.day}`;
};

export const createInitialStaffBookingLookupState = () => {
  const today = todayInVietnam();
  const filters = { name: "", phone: "", email: "", courtIds: [], fromDate: today, toDate: today };
  return {
    filters,
    query: { ...filters, courtIds: [] },
    statuses: ["SINGLE:CONFIRMED", "SINGLE:CHECKED_IN", "RECURRING:ACTIVE"],
    paymentStatuses: [],
    bookingType: "ALL",
  };
};

export function StaffBookingLookupProvider({ children }) {
  const [state, setState] = useState(createInitialStaffBookingLookupState);
  return <StaffBookingLookupContext.Provider value={{ state, setState }}>
    {children}
  </StaffBookingLookupContext.Provider>;
}

export function useStaffBookingLookupState() {
  const context = useContext(StaffBookingLookupContext);
  if (!context) throw new Error("StaffBookingLookupProvider is missing");
  return context;
}
