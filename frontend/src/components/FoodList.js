import { Button, Card, List, message, Select, Tooltip } from "antd";

import { useEffect, useState } from "react";
import { PlusOutlined } from "@ant-design/icons";

import { addItemToCart, getMenus, getRestaurants } from "../utils";

const { Option } = Select;

// Add to cart button
const AddToCartButton = ({ itemId, itemName, onCartChange }) => {
  const [loading, setLoading] = useState(false);

  const handleAddToCart = () => {
    if (loading) {
      return;
    }

    setLoading(true);

    addItemToCart(itemId)
      .then(() => {
        message.success("Added to your cart!");
        onCartChange();
      })
      .catch((err) => {
        message.error(err.message);
      })
      .finally(() => {
        setLoading(false);
      });
  };

  return (
    <Tooltip title="Add to cart">
      <Button
        className="add-to-cart-btn"
        loading={loading}
        type="primary"
        shape="circle"
        icon={<PlusOutlined />}
        onClick={handleAddToCart}
        aria-label={`Add ${itemName} to cart`}
      />
    </Tooltip>
  );
};

// Food list component
const FoodList = ({ onCartChange }) => {
  const [foodData, setFoodData] = useState([]);
  const [curRest, setCurRest] = useState();
  const [restaurants, setRestaurants] = useState([]);
  const [loading, setLoading] = useState(false);
  const [loadingRest, setLoadingRest] = useState(false);

  // Load all restaurants
  useEffect(() => {
    let cancelled = false;

    setLoadingRest(true);

    getRestaurants()
      .then((data) => {
        if (cancelled) {
          return;
        }

        setRestaurants(data);

        // Automatically select the first restaurant
        if (data.length > 0) {
          setCurRest(data[0].id);
        }
      })
      .catch((err) => {
        if (!cancelled) {
          message.error(err.message);
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoadingRest(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, []);

  // Load menu items when restaurant changes
  useEffect(() => {
    if (curRest == null) {
      return;
    }

    let cancelled = false;

    setLoading(true);
    setFoodData([]);

    getMenus(curRest)
      .then((data) => {
        if (!cancelled) {
          setFoodData(data);
        }
      })
      .catch((err) => {
        if (!cancelled) {
          message.error(err.message);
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
  }, [curRest]);

  return (
    <div className="food-page">
      {/* Page header */}
      <div className="food-page-header">
        <div>
          <h1 className="food-page-title">What are you craving?</h1>

          <p className="food-page-subtitle">
            Discover something delicious today.
          </p>
        </div>

        {/* Restaurant selector */}
        <Select
          className="restaurant-selector"
          value={curRest}
          onChange={setCurRest}
          placeholder="Select a restaurant"
          loading={loadingRest}
          size="large"
          aria-label="Select a restaurant"
        >
          {restaurants.map((item) => (
            <Option key={item.id} value={item.id}>
              {item.name}
            </Option>
          ))}
        </Select>
      </div>

      {/* Food list */}
      {curRest != null && (
        <List
          loading={loading}
          grid={{
            gutter: 24,
            xs: 1,
            sm: 2,
            md: 2,
            lg: 3,
            xl: 4,
            xxl: 4,
          }}
          dataSource={foodData}
          rowKey="id"
          locale={{
            emptyText: "No menu items available",
          }}
          renderItem={(item) => (
            <List.Item>
              <Card className="food-card" bordered={false}>
                {/* Product image */}
                <div className="food-image-container">
                  <img
                    className="food-image"
                    src={item.image_url}
                    alt={item.name}
                    loading="lazy"
                  />
                </div>

                {/* Product information */}
                <div className="food-info">
                  <h3 className="food-name">{item.name}</h3>

                  <p className="food-description" title={item.description}>
                    {item.description}
                  </p>

                  {/* Price and add button */}
                  <div className="food-card-footer">
                    <span className="food-price">${item.price.toFixed(2)}</span>

                    <AddToCartButton
                      itemId={item.id}
                      itemName={item.name}
                      onCartChange={onCartChange}
                    />
                  </div>
                </div>
              </Card>
            </List.Item>
          )}
        />
      )}
    </div>
  );
};

export default FoodList;
