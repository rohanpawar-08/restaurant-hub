/**
 * REST API response contracts for Admin Dashboard metrics.
 */
export interface DashboardSummaryApiResponse {
  totalOrders: number;
  confirmedOrders: number;
  preparingOrders: number;
  readyOrders: number;
  outForDeliveryOrders: number;
  totalCustomers: number;
  totalFoods: number;
  activeFoods: number;
}

/**
 * Real-time business analytics for admin dashboard.
 * Realized revenue and AOV are strictly calculated from DELIVERED orders.
 */
export interface DashboardAnalyticsApiResponse {
  todayOrders: number;
  todayRevenue: number;
  activeOrders: number;
  todayDelivered: number;
  todayCancelled: number;
  averageOrderValue: number;
  confirmedOrders: number;
  preparingOrders: number;
  readyOrders: number;
  outForDeliveryOrders: number;
  deliveredOrders: number;
  cancelledOrders: number;
  totalCustomers: number;
  totalFoods: number;
  activeFoods: number;
}

/**
 * Compact recent order data for quick dashboard inspection.
 */
export interface RecentOrderApiResponse {
  id: number;
  orderNumber: string;
  recipientName: string;
  total: number;
  status: string;
  createdAt: string;
}

/**
 * Daily sales trend entry.
 */
export interface DailySalesApiResponse {
  date: string;
  deliveredOrderCount: number;
  revenue: number;
}

/**
 * Top selling item derived from DELIVERED order item snapshots.
 */
export interface TopSellingItemApiResponse {
  foodName: string;
  quantitySold: number;
  revenue: number;
}

/**
 * Sales report response for a specified date range.
 */
export interface SalesReportApiResponse {
  totalOrders: number;
  deliveredOrders: number;
  cancelledOrders: number;
  revenue: number;
  averageOrderValue: number;
  cancellationRate: number;
  dailyTrend: DailySalesApiResponse[];
  topSellingItems: TopSellingItemApiResponse[];
}

/**
 * REST API payload for Admin order status updates.
 */
export interface UpdateOrderStatusApiRequest {
  status: 'CONFIRMED' | 'PREPARING' | 'READY' | 'OUT_FOR_DELIVERY' | 'DELIVERED' | 'CANCELLED';
  reason?: string;
}

/**
 * REST API payload for creating a category.
 */
export interface CreateCategoryApiRequest {
  name: string;
  slug: string;
}

/**
 * REST API payload for updating a category.
 */
export interface UpdateCategoryApiRequest {
  name: string;
  slug: string;
  active: boolean;
}

/**
 * REST API payload for creating a food menu item.
 */
export interface CreateFoodApiRequest {
  name: string;
  description: string;
  price: number;
  rating?: number;
  image?: string;
  veg: boolean;
  popular?: boolean;
  available?: boolean;
  categoryId: number;
}

/**
 * REST API payload for updating a food menu item.
 */
export interface UpdateFoodApiRequest {
  name: string;
  description: string;
  price: number;
  rating?: number;
  image?: string;
  veg: boolean;
  popular: boolean;
  available: boolean;
  categoryId: number;
}
