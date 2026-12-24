import {
  Layout,
  Typography,
  Button,
  message,
} from "antd";

import { LogoutOutlined } from "@ant-design/icons";

import {
  useState,
  useEffect,
  useCallback,
  useRef,
} from "react";

import FoodList from "./components/FoodList";
import LoginForm from "./components/LoginForm";
import MyCart from "./components/MyCart";
import SignupForm from "./components/SignupForm";
import MyOrders from "./components/MyOrders";

import { getCart, logout } from "./utils";

import "./App.css";

const { Header, Content } = Layout;
const { Title } = Typography;


function App() {
  const [authed, setAuthed] = useState(false);
  const [cartCount, setCartCount] = useState(0);
  const [loggingOut, setLoggingOut] = useState(false);

  const cartRequestRef = useRef(0);


  // Calculate total quantity in the cart
  const updateCartCount = useCallback((cart) => {
    cartRequestRef.current += 1;

    const count = cart?.order_items?.reduce(
      (sum, item) => sum + item.quantity,
      0
    ) ?? 0;

    setCartCount(count);
  }, []);


  // Refresh cart quantity from the backend
  const refreshCartCount = useCallback(async () => {
    const requestId = ++cartRequestRef.current;

    try {
      const cart = await getCart();

      if (requestId === cartRequestRef.current) {
        updateCartCount(cart);
      }
    } catch (error) {
      console.error("Failed to refresh cart count", error);
    }
  }, [updateCartCount]);


  // Load cart quantity after login
  useEffect(() => {
    if (authed) {
      refreshCartCount();
    }

    return () => {
      cartRequestRef.current += 1;
    };
  }, [authed, refreshCartCount]);


  // Handle logout
  const handleLogout = async () => {
    if (loggingOut) {
      return;
    }

    setLoggingOut(true);

    try {
      await logout();

      setAuthed(false);
      setCartCount(0);

      message.success("Logged out successfully!");
    } catch (error) {
      message.error("Failed to log out.");
    } finally {
      setLoggingOut(false);
    }
  };


  return (
    <Layout className="app-layout">
      {/* Navigation bar */}
      <Header className="app-header">
        <div className="header-container">
          <Title level={2} className="app-logo">
            FoodieHub
          </Title>

          {authed ? (
            <div className="header-actions">
              <MyOrders />

              <MyCart
                cartCount={cartCount}
                onCartChange={updateCartCount}
              />

              <Button
                type="text"
                icon={<LogoutOutlined />}
                className="logout-button"
                loading={loggingOut}
                onClick={handleLogout}
              >
                Logout
              </Button>
            </div>
          ) : (
            <SignupForm />
          )}
        </div>
      </Header>

      {/* Main content */}
      <Content className="app-content">
        {authed ? (
          <FoodList onCartChange={refreshCartCount} />
        ) : (
          <div className="login-container">
            <div className="login-card">
              <h1 className="login-title">
                Welcome back
              </h1>

              <p className="login-subtitle">
                Sign in to discover your favorite food.
              </p>

              <LoginForm onSuccess={() => setAuthed(true)} />
            </div>
          </div>
        )}
      </Content>
    </Layout>
  );
}

export default App;