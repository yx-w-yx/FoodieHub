import {
  Button,
  Drawer,
  List,
  Tag,
  Typography,
  Empty,
  message,
  Spin,
} from "antd";

import {
  ProfileOutlined,
  RightOutlined,
  ArrowLeftOutlined,
} from "@ant-design/icons";

import { useState, useRef } from "react";

import {
  getOrders,
  getOrderDetails,
} from "../utils";

const { Text } = Typography;


const MyOrders = () => {
  const [visible, setVisible] = useState(false);
  const [orders, setOrders] = useState([]);
  const [selectedOrder, setSelectedOrder] = useState(null);
  const [loading, setLoading] = useState(false);
  const [detailLoading, setDetailLoading] = useState(false);
  const [loadError, setLoadError] = useState(false);

  const requestIdRef = useRef(0);


  // Format order creation time
  const formatDate = (date) => {
    return new Date(date).toLocaleString("en-US", {
      year: "numeric",
      month: "short",
      day: "numeric",
      hour: "numeric",
      minute: "2-digit",
    });
  };


  // Load order history
  const loadOrders = async () => {
    const requestId = ++requestIdRef.current;

    setLoading(true);
    setLoadError(false);

    try {
      const data = await getOrders();

      if (requestId === requestIdRef.current) {
        setOrders(data);
      }
    } catch (error) {
      if (requestId === requestIdRef.current) {
        setLoadError(true);

        message.error(
          error.status === 401
            ? "Please log in again."
            : "Failed to load your orders."
        );
      }
    } finally {
      if (requestId === requestIdRef.current) {
        setLoading(false);
      }
    }
  };


  // Open order history
  const handleOpen = () => {
    setVisible(true);
    setSelectedOrder(null);
    setDetailLoading(false);
    loadOrders();
  };


  // Close drawer
  const handleClose = () => {
    requestIdRef.current += 1;

    setVisible(false);
    setSelectedOrder(null);
    setLoading(false);
    setDetailLoading(false);
  };


  // Load selected order details
  const handleViewDetails = async (orderId) => {
    const requestId = ++requestIdRef.current;

    setDetailLoading(true);

    try {
      const data = await getOrderDetails(orderId);

      if (requestId === requestIdRef.current) {
        setSelectedOrder(data);
      }
    } catch (error) {
      if (requestId === requestIdRef.current) {
        message.error("Failed to load order details.");
      }
    } finally {
      if (requestId === requestIdRef.current) {
        setDetailLoading(false);
      }
    }
  };


  return (
    <>
      <Button
        type="text"
        className="orders-button"
        icon={<ProfileOutlined />}
        onClick={handleOpen}
      >
        My Orders
      </Button>

      <Drawer
        title={selectedOrder ? "Order Details" : "My Orders"}
        open={visible}
        onClose={handleClose}
        width={520}
      >
        <Spin spinning={loading || detailLoading}>

          {!selectedOrder ? (
            <>
              {loadError ? (
                <Empty description="Unable to load orders">
                  <Button type="primary" onClick={loadOrders}>
                    Retry
                  </Button>
                </Empty>
              ) : (
                <List
                  dataSource={orders}
                  rowKey="order_id"
                  locale={{
                    emptyText: loading ? null : (
                      <Empty description="No orders yet" />
                    ),
                  }}
                  renderItem={(order) => (
                    <List.Item>
                      <button
                        type="button"
                        className="order-history-card"
                        disabled={detailLoading}
                        onClick={() =>
                          handleViewDetails(order.order_id)
                        }
                      >
                        <div className="order-history-info">
                          <div className="order-history-title">
                            Order #{order.order_id}

                            <Tag color="green">
                              {order.status}
                            </Tag>
                          </div>

                          <div className="order-history-date">
                            {formatDate(order.created_at)}
                          </div>

                          <div className="order-history-price">
                            ${Number(order.total_price).toFixed(2)}
                          </div>
                        </div>

                        <RightOutlined />
                      </button>
                    </List.Item>
                  )}
                />
              )}
            </>
          ) : (
            <>
              {/* Back button */}
              <Button
                type="text"
                icon={<ArrowLeftOutlined />}
                className="order-back-button"
                onClick={() => setSelectedOrder(null)}
              >
                Back to orders
              </Button>

              {/* Order summary */}
              <div className="order-summary">
                <div className="order-summary-header">
                  <Text strong style={{ fontSize: 20 }}>
                    Order #{selectedOrder.order_id}
                  </Text>

                  <Tag color="green">
                    {selectedOrder.status}
                  </Tag>
                </div>

                <div className="order-history-date">
                  {formatDate(selectedOrder.created_at)}
                </div>
              </div>

              {/* Order items */}
              <List
                dataSource={selectedOrder.items}
                renderItem={(item, index) => (
                  <List.Item key={index}>
                    <div className="order-detail-item">
                      <div>
                        <Text strong>
                          {item.item_name}
                        </Text>

                        <div>
                          <Text type="secondary">
                            ${Number(item.unit_price).toFixed(2)}
                            {" × "}
                            {item.quantity}
                          </Text>
                        </div>
                      </div>

                      <Text strong>
                        $
                        {(
                          item.unit_price * item.quantity
                        ).toFixed(2)}
                      </Text>
                    </div>
                  </List.Item>
                )}
              />

              {/* Total price */}
              <div className="order-detail-total">
                <span>Total</span>

                <span>
                  ${Number(selectedOrder.total_price).toFixed(2)}
                </span>
              </div>
            </>
          )}
        </Spin>
      </Drawer>
    </>
  );
};

export default MyOrders;