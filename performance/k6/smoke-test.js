import http from "k6/http";
import { check, sleep } from "k6";

// Configure the smoke test
export const  options = {
    vus:1,
    iterations: 5,

    thresholds: {
        http_req_failed: ["rate==0"],
        checks:["rate==1"],
    },
};

// Backend server address
const BASE_URL = "http://host.docker.internal:8080";

// Test scenario
export default function() {

    // 1. Get all restaurants and menus
    const restaurantsResponse = http.get(
        `${BASE_URL}/restaurants/menu`
    );
    check(restaurantsResponse, {
        "restaurants status is 200": (r) => r.status === 200,

        "restaurants response is not empty": (r) => r.body && r.body.length > 0,
    });

    //2.Get menu items for restaurant 1
    const menuResponse = http.get(
        `${BASE_URL}/restaurant/1/menu`
    );

    check(menuResponse, {
        "menu statu is 200": (r) => r.status === 200,

        "menu response is not empty": (r) => r.body && r.body.length > 0,
    });


    // 3. Simulate user thinking time
    sleep(1);

    
}