export const login = (credentials) => {
  const loginUrl = `/login?username=${credentials.username}&password=${credentials.password}`;

  return fetch(loginUrl, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
  }).then((response) => {
    if (response.status < 200 || response.status >= 300) {
      throw Error("failed to login");
    }
  });
  // Promise(Pending, Fullfilled, Rejected)
  // .then / .catch /.finally returns another Promise
  // promise can be chained with .then .catch. .finally
};

export const signup = (data) => {
  const signupUrl = "/signup";
  return fetch(signupUrl, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
    body: JSON.stringify(data),
  }).then((response) => {
    if (response.status < 200 || response.status >= 300) {
      throw Error("Failed to sign up");
    }
  });
};

export const getMenus = (restId) => {
  return fetch(`/restaurant/${restId}/menu`).then((response) => {
    if (response.status < 200 || response.status >= 300) {
      throw Error("Failed to load menu");
    }

    return response.json();
  });
};

export const getRestaurants = () => {
  return fetch(`/restaurants/menu`).then((response) => {
    if (response.status < 200 || response.status >= 300) {
      throw Error("failed to login");
    }

    return response.json();
  });
};

export const getCart = () => {
  return fetch("/cart").then((response) => {
    if (response.status < 200 || response.status >= 300) {
      throw Error("failed to login");
    }

    return response.json();
  });
};

export const checkout = (idempotencyKey) => {
  return fetch("/cart/checkout", {
    method: "POST",
    headers: {
      "Idempotency-Key": idempotencyKey,
    },
    credentials: "same-origin",
  }).then((response) => {
    if (!response.ok) {
      const error = new Error("Failed to checkout");
      error.status = response.status;
      throw error;
    }
    return response.json();
  });
};

export const addItemToCart = (itemId) => {
  const payload = {
    menu_id: itemId,
  };

  return fetch(`/cart`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
    body: JSON.stringify(payload),
  }).then((response) => {
    if (response.status < 200 || response.status >= 300) {
      throw Error("Fail to add menu item to shopping cart");
    }
  });
};

export const updateCartItemQuantity = async (itemId, quantity) => {
  const response = await fetch(`/cart/items/${itemId}`, {
    method: "PATCH",
    headers: {"Content-Type": "application/json",
    },
    credentials: "same-origin",
    body: JSON.stringify({
      quantity,
    }),
  });

  if(!response.ok) {
    const error = new Error("Failed to update item quantity");
    error.status = response.status;
    throw error;
  }
};

export const removeCartItem = async (itemId) => {
  const response = await fetch(`/cart/items/${itemId}`, {
    method: "DELETE",
    credentials: "same-origin",
  });

  if(!response.ok) {
    const error = new Error("Failed to remove cart item");
    error.status = response.status;
    throw error;
  }
};

// Get order history
export const getOrders = async () => {
  const response = await fetch("/orders", {
    method: "GET",
    credentials: "same-origin",
  });

  if (!response.ok) {
    const error = new Error("Failed to load orders");
    error.status = response.status;
    throw error;
  }

  return response.json();
};


// Get order details
export const getOrderDetails = async (orderId) => {
  const response = await fetch(`/orders/${orderId}`, {
    method: "GET",
    credentials: "same-origin",
  });

  if (!response.ok) {
    const error = new Error("Failed to load order details");
    error.status = response.status;
    throw error;
  }

  return response.json();
};


// Logout
export const logout = async () => {
  const response = await fetch("/logout", {
    method: "POST",
    credentials: "same-origin",
  });

  if (!response.ok) {
    throw new Error("Failed to log out");
  }
};