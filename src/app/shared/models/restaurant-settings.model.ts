export interface RestaurantSettings {
  id: number;
  restaurantName: string;
  tagline?: string | null;
  phone: string;
  email: string;
  addressLine1: string;
  addressLine2?: string | null;
  city: string;
  state: string;
  pinCode: string;
  currencyCode: string;
  currencySymbol: string;
  deliveryFee: number;
  freeDeliveryThreshold: number;
  minimumOrderAmount?: number;
  estimatedDeliveryMinutes: number;
  gstin?: string | null;
  fssaiNumber?: string | null;
  openingTime?: string | null;
  closingTime?: string | null;
  timezone?: string | null;
  acceptingOrders: boolean;
  logoUrl?: string | null;
  heroImageUrl?: string | null;
  primaryColor?: string | null;
  secondaryColor?: string | null;
}

export interface UpdateRestaurantSettingsPayload {
  restaurantName: string;
  tagline?: string | null;
  phone: string;
  email: string;
  addressLine1: string;
  addressLine2?: string | null;
  city: string;
  state: string;
  pinCode: string;
  currencyCode: string;
  currencySymbol: string;
  deliveryFee: number;
  freeDeliveryThreshold: number;
  minimumOrderAmount?: number;
  estimatedDeliveryMinutes: number;
  gstin?: string | null;
  fssaiNumber?: string | null;
  openingTime?: string | null;
  closingTime?: string | null;
  timezone?: string | null;
  acceptingOrders: boolean;
  logoUrl?: string | null;
  heroImageUrl?: string | null;
  primaryColor?: string | null;
  secondaryColor?: string | null;
}

export interface RestaurantAvailability {
  acceptingOrders: boolean;
  currentlyOpen: boolean;
  pincodeServiceable: boolean | null;
  canPlaceOrder: boolean;
  minimumOrderAmount: number;
  deliveryFee: number;
  freeDeliveryThreshold: number;
  estimatedDeliveryMinutes: number;
  message: string;
}

export interface ServiceablePincode {
  id: number;
  pincode: string;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface OperatingHour {
  id?: number;
  dayOfWeek: string;
  openTime: string | null;
  closeTime: string | null;
  closed: boolean;
}

export interface MediaUploadResponse {
  url: string;
  publicId: string;
}

export interface MediaStatusResponse {
  available: boolean;
  provider: string;
}
