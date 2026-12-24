import http from "k6/http";
import { check, sleep } from "k6";
import { Trend } from "k6/metrics";

// Custom performance metrics
const restaurantsDuration = new Trend("restaurants_duration", true);

const menuDuration = new Trend("menu_duration", true);

// Load test configuration
export const options = {
  vus: 100,
  duration: "2m",

  thresholds: {
    http_req_failed: ["rate<0.01"],
    checks: ["rate>0.99"],
  },

  summaryTrendStats: ["avg", "min", "med", "max", "p(90)", "p(95)", "p(99)"],
};

// Backend server address
const BASE_URL = "http://host.docker.internal:8080";

//Validate JSON response
function hasValidData(response) {
  try {
    const data = response.json();

    return Array.isArray(data) && data.length > 0;
  } catch (error) {
    return false;
  }
}

// Main test scenario
export default function () {
  //1.Get all restaurants and menus
  const restaurantsResponse = http.get(`${BASE_URL}/restaurants/menu`, {
    tags: {
      name: "GetAllRestaurants",
    },
  });

  // Record response time
  restaurantsDuration.add(restaurantsResponse.timings.duration);

  // Validate response
  check(restaurantsResponse, {
    "restaurants status is 200": (r) => r.status === 200,

    "restaurant data is valid": (r) => hasValidData(r),
  });

  // 2.Get menu items for restaurant 1
  const menuResponse = http.get(`${BASE_URL}/restaurant/1/menu`, {
    tags: { name: "GetRestaurantMenu" },
  });

  // Record response time
  menuDuration.add(menuResponse.timings.duration);

  // Validate response
  check(menuResponse, {
    "menu status is 200": (r) => r.status === 200,
    "menu data is valid": (r) => hasValidData(r),
  });

  // 3.Simulate user thinking time
  sleep(1);
}
