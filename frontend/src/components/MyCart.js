import {
  Button,
  Drawer,
  List,
  message,
  Typography,
  Space,
  Popconfirm,
  Badge,
} from "antd";
import { useEffect, useState, useRef } from "react";
import {
  PlusOutlined,
  MinusOutlined,
  DeleteOutlined,
  ShoppingCartOutlined,
} from "@ant-design/icons";
import {
  checkout,
  getCart,
  removeCartItem,
  updateCartItemQuantity,
} from "../utils";

const { Text } = Typography;

const createCartSnapshot = (cartData) => {
  const items = cartData.order_items
    .map((item) => ({
      menuItemId: item.menu_item_id,
      quantity: item.quantity,
      price: item.price,
    }))
    .sort((a, b) => a.menuItemId - b.menuItemId);

  return JSON.stringify(items);
};
const MyCart = ({ cartCount, onCartChange }) => {
  const [cartVisible, setCartVisible] = useState(false);
  const [cartData, setCartData] = useState();
  const [loading, setLoading] = useState(false);
  const [checking, setChecking] = useState(false);
  const [updating, setUpdating] = useState(false);

  const idempotencyKeyRef = useRef(null);
  const checkoutLockRef = useRef(false);
  const cartSnapshotRef = useRef(null);
  const checkoutUncertainRef = useRef(false);
  const updateLockRef = useRef(false);

  useEffect(() => {
    if (!cartVisible) {
      return;
    }

    let cancelled = false;

    setLoading(true);

    getCart()
      .then((data) => {
        if (!cancelled) {
          setCartData(data);
          onCartChange(data);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setCartData(undefined);
          message.error("Failed to load your cart.");
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [cartVisible, onCartChange]);

  const handleCartUpdate = async (action) => {
    // Prevent concurrent cart operations
    if (updateLockRef.current || checkoutLockRef.current) {
      return;
    }

    updateLockRef.current = true;
    setUpdating(true);

    try {
      await action();
    } catch (error) {
      if (error.status === 401) {
        message.error("Please log in again.");
      } else if (error.status === 404) {
        message.error("This item is no longer in your cart.");
      } else {
        message.error("Failed to update your cart.");
      }
    }

    try {
      // Reload the latest cart data
      const updatedCart = await getCart();

      setCartData(updatedCart);

      // Update the cart badge
      onCartChange(updatedCart);
    } catch (error) {
      setCartData(undefined);

      message.error("Failed to refresh your cart. Please reopen it.");
    } finally {
      updateLockRef.current = false;
      setUpdating(false);
    }
  };

  const handleIncrease = (item) => {
    return handleCartUpdate(() =>
      updateCartItemQuantity(item.order_item_id, item.quantity + 1),
    );
  };

  const handleDecrease = (item) => {
    if (item.quantity <= 1) {
      return;
    }

    return handleCartUpdate(() =>
      updateCartItemQuantity(item.order_item_id, item.quantity - 1),
    );
  };

  const handleRemove = (item) => {
    return handleCartUpdate(() => removeCartItem(item.order_item_id));
  };

  const onCheckOut = async () => {
    //Prevent duplicate submissions
    if (checkoutLockRef.current || updateLockRef.current || loading) {
      return;
    }

    checkoutLockRef.current = true;
    setChecking(true);

    try {
      const currentSnapshot = createCartSnapshot(cartData);
      if (
        checkoutUncertainRef.current &&
        cartSnapshotRef.current !== currentSnapshot
      ) {
        const confirmed = window.confirm(
          "Your previous order may have been placed. " +
            "Please check your order history before placing a new order. " +
            "Do you want to continue?",
        );

        if (!confirmed) {
          return;
        }

        checkoutUncertainRef.current = false;
      }

      // Generate a key only if one does not already exist
      if (
        !idempotencyKeyRef.current ||
        cartSnapshotRef.current !== currentSnapshot
      ) {
        idempotencyKeyRef.current = crypto.randomUUID();
        cartSnapshotRef.current = currentSnapshot;
      }

      //Send checkout request
      const order = await checkout(idempotencyKeyRef.current);

      // Clear the key after successful checkout
      idempotencyKeyRef.current = null;
      cartSnapshotRef.current = null;
      checkoutUncertainRef.current = false;

      message.success(`Order #${order.order_id} placed successfully!`);

      checkoutUncertainRef.current = false;

      setCartVisible(false);
      setCartData(undefined);

      // Refresh the cart badge after checkout
      onCartChange({ order_items: [] });
    } catch (error) {
      if (error.status === 409) {
        checkoutUncertainRef.current = false;
        message.error("Insufficient stock. Please update your cart.");
      } else if (error.status === 401) {
        message.error("Please log in again.");
      } else if (error.status === 400) {
        message.error("Invalid checkout request.");
      } else {
        checkoutUncertainRef.current = true;
        message.error(
          "Order status is uncertain. Please retry or check your order history.",
        );
      }
    } finally {
      checkoutLockRef.current = false;
      setChecking(false);
    }
  };
  const onCloseDrawer = () => {
    if (checkoutLockRef.current || updateLockRef.current) {
      return;
    }
    setCartVisible(false);
  };
  const onOpenDrawer = () => {
    setCartVisible(true);
  };
  return (
    <>
      <Badge
        count={cartCount}
        overflowCount={99}
        offset={[-2, 2]}
        className="cart-badge"
      >
        <Button
          type="primary"
          shape="round"
          icon={<ShoppingCartOutlined />}
          onClick={onOpenDrawer}
          className="cart-button"
        >
          Cart
        </Button>
      </Badge>

      <Drawer
        title="My Shopping Cart"
        onClose={onCloseDrawer}
        open={cartVisible}
        width={520}
        footer={
          <div
            style={{
              display: "flex",
              justifyContent: "space-between",
            }}
          >
            <Text strong style={{ fontSize: 18 }}>
              Total: ${cartData?.total_price?.toFixed(2) ?? "0.00"}
            </Text>
            <div>
              <Button
                onClick={onCloseDrawer}
                disabled={checking || updating}
                style={{ marginRight: 8 }}
              >
                Cancel
              </Button>

              <Button
                onClick={onCheckOut}
                type="primary"
                loading={checking}
                disabled={
                  loading ||
                  checking ||
                  updating ||
                  !cartData?.order_items?.length
                }
              >
                Checkout
              </Button>
            </div>
          </div>
        }
      >
        <List
          loading={loading}
          itemLayout="horizontal"
          dataSource={cartData?.order_items}
          rowKey="order_item_id"
          locale={{ emptyText: "Your cart is empty" }}
          renderItem={(item) => (
            <List.Item>
              <div
                style={{
                  display: "flex",
                  alignItems: "center",
                  justifyContent: "space-between",
                  width: "100%",
                  gap: 12,
                  flexWrap: "wrap",
                }}
              >
                {/*Product information */}
                <div style={{ flex: 1, minWidth: 120 }}>
                  <Text strong>{item.menu_item_name}</Text>

                  <div>
                    <Text type="secondary">${item.price.toFixed(2)} each</Text>
                  </div>
                </div>

                {/*Quantity controls */}
                <Space size={10}>
                  <Button
                    size="small"
                    shape="circle"
                    icon={<MinusOutlined />}
                    aria-label={`Decrease ${item.menu_item_name} quantity`}
                    disabled={
                      item.quantity <= 1 || updating || checking || loading
                    }
                    onClick={() => handleDecrease(item)}
                  />

                  <Text strong>{item.quantity}</Text>

                  <Button
                    size="small"
                    shape="circle"
                    icon={<PlusOutlined />}
                    aria-label={`Increase ${item.menu_item_name} quantity`}
                    disabled={updating || checking || loading}
                    onClick={() => handleIncrease(item)}
                  />
                </Space>
                {/* Subtotal */}
                <Text
                  strong
                  style={{
                    minWidth: 65,
                    textAlign: "right",
                  }}
                >
                  ${(item.price * item.quantity).toFixed(2)}
                </Text>

                {/* Remove item */}
                <Popconfirm
                  title="Remove this item from your cart?"
                  onConfirm={() => handleRemove(item)}
                  okText="Remove"
                  cancelText="Cancel"
                  okButtonProps={{ danger: true }}
                  disabled={updating || checking || loading}
                >
                  <Button
                    type="text"
                    danger
                    icon={<DeleteOutlined />}
                    aria-label={`Remove ${item.menu_item_name}`}
                    disabled={updating || checking || loading}
                  />
                </Popconfirm>
              </div>
            </List.Item>
          )}
        />
      </Drawer>
    </>
  );
};

export default MyCart;
