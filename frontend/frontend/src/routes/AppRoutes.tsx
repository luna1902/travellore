import { Route, Routes } from "react-router-dom";
import Home from "../pages/Home";
import NotFound from "../pages/NotFound";
import Destinations from "../pages/Destinations";
import Wishlist from "../pages/Wishlist";
import Registration from "../pages/Registration";
import NewTrip from "../pages/CreateNewTrip";
import ForgotPassword from "../pages/ForgotPassword";

const AppRoutes = () => {
  return (
    <Routes>
      <Route path="/" element={<Home/>} />
      <Route path="*" element={<NotFound/>} />
      <Route path="/destinations" element={<Destinations/>} />
      <Route path="/wishlist" element={<Wishlist/>} />
      <Route path="/forgot-password" element={<ForgotPassword/>} />
      <Route path="/create-new-trip" element={<NewTrip/>} />
      <Route path="/registration" element={<Registration/>} />
    </Routes>
  );
};

export default AppRoutes;
