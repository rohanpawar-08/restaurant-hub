import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { of, throwError } from 'rxjs';
import { Dashboard } from './dashboard';
import { AdminService } from '../../../../core/services/admin.service';
import {
  DashboardAnalyticsApiResponse,
  DashboardSummaryApiResponse,
  RecentOrderApiResponse,
  SalesReportApiResponse,
} from '../../../../core/api/models/admin-api.model';

describe('Admin Dashboard', () => {
  let component: Dashboard;
  let fixture: ComponentFixture<Dashboard>;
  let adminService: AdminService;

  const mockSummary: DashboardSummaryApiResponse = {
    totalOrders: 45,
    confirmedOrders: 10,
    preparingOrders: 8,
    readyOrders: 4,
    outForDeliveryOrders: 3,
    totalCustomers: 60,
    totalFoods: 35,
    activeFoods: 32,
  };

  const mockAnalytics: DashboardAnalyticsApiResponse = {
    todayOrders: 12,
    todayRevenue: 4500.5,
    activeOrders: 5,
    todayDelivered: 8,
    todayCancelled: 1,
    averageOrderValue: 562.56,
    confirmedOrders: 2,
    preparingOrders: 2,
    readyOrders: 1,
    outForDeliveryOrders: 0,
    deliveredOrders: 40,
    cancelledOrders: 4,
    totalCustomers: 60,
    totalFoods: 35,
    activeFoods: 32,
  };

  const mockRecentOrders: RecentOrderApiResponse[] = [
    {
      id: 201,
      orderNumber: 'RH-20260929-TEST001',
      recipientName: 'Aarav Patel',
      total: 750,
      status: 'CONFIRMED',
      createdAt: '2026-09-29T11:30:00',
    },
    {
      id: 202,
      orderNumber: 'RH-20260929-TEST002',
      recipientName: 'Diya Sharma',
      total: 1200,
      status: 'DELIVERED',
      createdAt: '2026-09-29T10:15:00',
    },
  ];

  const mockSalesReport: SalesReportApiResponse = {
    totalOrders: 25,
    deliveredOrders: 20,
    cancelledOrders: 2,
    revenue: 10500,
    averageOrderValue: 525,
    cancellationRate: 8,
    dailyTrend: [
      { date: '2026-09-28', deliveredOrderCount: 10, revenue: 5000 },
      { date: '2026-09-29', deliveredOrderCount: 10, revenue: 5500 },
    ],
    topSellingItems: [
      { foodName: 'Paneer Butter Masala', quantitySold: 30, revenue: 7500 },
      { foodName: 'Butter Naan', quantitySold: 50, revenue: 3000 },
    ],
  };

  const mockZeroAnalytics: DashboardAnalyticsApiResponse = {
    todayOrders: 0,
    todayRevenue: 0,
    activeOrders: 0,
    todayDelivered: 0,
    todayCancelled: 0,
    averageOrderValue: 0,
    confirmedOrders: 0,
    preparingOrders: 0,
    readyOrders: 0,
    outForDeliveryOrders: 0,
    deliveredOrders: 0,
    cancelledOrders: 0,
    totalCustomers: 0,
    totalFoods: 0,
    activeFoods: 0,
  };

  const mockZeroSalesReport: SalesReportApiResponse = {
    totalOrders: 0,
    deliveredOrders: 0,
    cancelledOrders: 0,
    revenue: 0,
    averageOrderValue: 0,
    cancellationRate: 0,
    dailyTrend: [],
    topSellingItems: [],
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Dashboard],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        AdminService,
      ],
    }).compileComponents();

    adminService = TestBed.inject(AdminService);
  });

  function setupSpies(options?: {
    analytics?: DashboardAnalyticsApiResponse;
    summary?: DashboardSummaryApiResponse;
    recent?: RecentOrderApiResponse[];
    report?: SalesReportApiResponse;
  }) {
    const analytics = options?.analytics ?? mockAnalytics;
    const summary = options?.summary ?? mockSummary;
    const recent = options?.recent ?? mockRecentOrders;
    const report = options?.report ?? mockSalesReport;

    const summarySpy = vi.spyOn(adminService, 'getDashboardSummary').mockImplementation(() => {
      (adminService as any).dashboardSummaryState.set(summary);
      return of(summary);
    });

    const analyticsSpy = vi.spyOn(adminService, 'getDashboardAnalytics').mockImplementation(() => {
      (adminService as any).dashboardAnalyticsState.set(analytics);
      return of(analytics);
    });

    const recentSpy = vi.spyOn(adminService, 'getRecentOrders').mockImplementation(() => {
      (adminService as any).recentOrdersState.set(recent);
      return of(recent);
    });

    const reportSpy = vi.spyOn(adminService, 'getSalesReport').mockImplementation(() => {
      (adminService as any).salesReportState.set(report);
      return of(report);
    });

    return { summarySpy, analyticsSpy, recentSpy, reportSpy };
  }

  it('dashboard loads: creates dashboard component and triggers API calls on initialization', () => {
    const spies = setupSpies();

    fixture = TestBed.createComponent(Dashboard);
    component = fixture.componentInstance;
    fixture.detectChanges();

    expect(component).toBeTruthy();
    expect(spies.analyticsSpy).toHaveBeenCalled();
    expect(spies.recentSpy).toHaveBeenCalled();
    expect(spies.reportSpy).toHaveBeenCalled();
    expect(spies.summarySpy).toHaveBeenCalled();
  });

  it('summary cards: displays real database order data with realized revenue from DELIVERED orders', () => {
    setupSpies();

    fixture = TestBed.createComponent(Dashboard);
    component = fixture.componentInstance;
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;

    // Today's orders
    expect(compiled.querySelector('.today-orders-card')?.textContent).toContain('12');
    // Today's revenue (DELIVERED only, formatted with ₹)
    expect(compiled.querySelector('.revenue-card')?.textContent).toContain('₹4,500.50');
    // Active orders
    expect(compiled.querySelector('.active-card')?.textContent).toContain('5');
    // Delivered orders today
    expect(compiled.querySelector('.delivered-card')?.textContent).toContain('8');
    // Cancelled orders today
    expect(compiled.querySelector('.cancelled-card')?.textContent).toContain('1');
    // Average order value
    expect(compiled.querySelector('.aov-card')?.textContent).toContain('₹562.56');
  });

  it('status counts: displays real counts for all 6 order statuses', () => {
    setupSpies();

    fixture = TestBed.createComponent(Dashboard);
    component = fixture.componentInstance;
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('.status-confirmed')?.textContent).toContain('2');
    expect(compiled.querySelector('.status-preparing')?.textContent).toContain('2');
    expect(compiled.querySelector('.status-ready')?.textContent).toContain('1');
    expect(compiled.querySelector('.status-delivery')?.textContent).toContain('0');
    expect(compiled.querySelector('.status-delivered')?.textContent).toContain('40');
    expect(compiled.querySelector('.status-cancelled')?.textContent).toContain('4');
  });

  it('sales trend: renders daily trend bars and values for delivered orders and revenue', () => {
    setupSpies();

    fixture = TestBed.createComponent(Dashboard);
    component = fixture.componentInstance;
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    const barGroups = compiled.querySelectorAll('.chart-bar-group');
    expect(barGroups.length).toBe(2);
    expect(compiled.textContent).toContain('10 ord');
    expect(compiled.textContent).toContain('₹5,000.00');
    expect(compiled.textContent).toContain('₹5,500.00');
  });

  it('top items: displays top selling items calculated from DELIVERED order item snapshots', () => {
    setupSpies();

    fixture = TestBed.createComponent(Dashboard);
    component = fixture.componentInstance;
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Paneer Butter Masala');
    expect(compiled.textContent).toContain('30 units');
    expect(compiled.textContent).toContain('₹7,500.00');
    expect(compiled.textContent).toContain('Butter Naan');
    expect(compiled.textContent).toContain('50 units');
    expect(compiled.textContent).toContain('₹3,000.00');
  });

  it('recent orders: renders compact recent orders with order numbers, recipients, and status badges', () => {
    setupSpies();

    fixture = TestBed.createComponent(Dashboard);
    component = fixture.componentInstance;
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('RH-20260929-TEST001');
    expect(compiled.textContent).toContain('Aarav Patel');
    expect(compiled.textContent).toContain('CONFIRMED');
    expect(compiled.textContent).toContain('RH-20260929-TEST002');
    expect(compiled.textContent).toContain('Diya Sharma');
    expect(compiled.textContent).toContain('DELIVERED');
  });

  it('zero-data state: displays safe zero values ₹0.00 and zero-data states without null/NaN', () => {
    setupSpies({
      analytics: mockZeroAnalytics,
      recent: [],
      report: mockZeroSalesReport,
    });

    fixture = TestBed.createComponent(Dashboard);
    component = fixture.componentInstance;
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    // Revenue formatted safely
    expect(compiled.querySelector('.revenue-card')?.textContent).toContain('₹0.00');
    expect(compiled.querySelector('.aov-card')?.textContent).toContain('₹0.00');
    expect(compiled.querySelector('.today-orders-card')?.textContent).toContain('0');
    // Empty states
    expect(compiled.textContent).toContain('No Delivered Sales In This Period');
    expect(compiled.textContent).toContain('No Delivered Items Sold Yet');
    expect(compiled.textContent).toContain('No Recent Orders Found');
    // No NaN or undefined in the rendered DOM
    expect(compiled.textContent).not.toContain('NaN');
    expect(compiled.textContent).not.toContain('undefined');
  });

  it('error state: displays error alert and triggers retry when API fails', () => {
    vi.spyOn(adminService, 'getDashboardAnalytics').mockImplementation(() => {
      (adminService as any).errorState.set('Failed to connect to backend server');
      return throwError(() => new Error('Failed to connect to backend server'));
    });
    vi.spyOn(adminService, 'getDashboardSummary').mockImplementation(() => of(mockSummary));
    vi.spyOn(adminService, 'getRecentOrders').mockImplementation(() => of([]));
    vi.spyOn(adminService, 'getSalesReport').mockImplementation(() => of(mockSalesReport));

    fixture = TestBed.createComponent(Dashboard);
    component = fixture.componentInstance;
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Failed to connect to backend server');

    // Test retry
    const retrySpy = vi.spyOn(adminService, 'getDashboardAnalytics').mockImplementation(() => {
      (adminService as any).errorState.set(null);
      (adminService as any).dashboardAnalyticsState.set(mockAnalytics);
      return of(mockAnalytics);
    });

    const retryBtn = compiled.querySelector('.btn-retry') as HTMLButtonElement;
    retryBtn.click();
    fixture.detectChanges();

    expect(retrySpy).toHaveBeenCalled();
  });

  it('report presets: switches date preset to Today, Last 7 Days, and Last 30 Days', () => {
    const spies = setupSpies();

    fixture = TestBed.createComponent(Dashboard);
    component = fixture.componentInstance;
    fixture.detectChanges();

    // Preset Today
    component.applyPreset('today');
    expect(component.selectedPreset()).toBe('today');
    expect(spies.reportSpy).toHaveBeenCalled();

    // Preset 30 Days
    component.applyPreset('30days');
    expect(component.selectedPreset()).toBe('30days');
    expect(spies.reportSpy).toHaveBeenCalled();

    // Preset 7 Days
    component.applyPreset('7days');
    expect(component.selectedPreset()).toBe('7days');
    expect(spies.reportSpy).toHaveBeenCalled();
  });

  it('custom date range: applies valid range and rejects invalid date range', () => {
    const spies = setupSpies();

    fixture = TestBed.createComponent(Dashboard);
    component = fixture.componentInstance;
    fixture.detectChanges();

    // Invalid: start after end
    component.customFrom.set('2026-09-30');
    component.customTo.set('2026-09-01');
    component.applyCustomRange();
    expect(component.dateRangeError()).toBe('Start date cannot be after end date.');

    // Invalid: missing dates
    component.customFrom.set('');
    component.customTo.set('');
    component.applyCustomRange();
    expect(component.dateRangeError()).toBe('Please select both start and end dates.');

    // Valid: custom range
    component.customFrom.set('2026-09-01');
    component.customTo.set('2026-09-15');
    component.applyCustomRange();
    expect(component.dateRangeError()).toBeNull();
    expect(component.selectedPreset()).toBe('custom');
    expect(spies.reportSpy).toHaveBeenCalledWith('2026-09-01', '2026-09-15');
  });

  it('editorial styling: renders editorial overline, Phosphor icons, and avoids decorative emojis', () => {
    setupSpies();

    fixture = TestBed.createComponent(Dashboard);
    component = fixture.componentInstance;
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;

    // Editorial overline
    const overline = compiled.querySelector('.dashboard-overline');
    expect(overline?.textContent?.trim()).toBe('OPERATIONS DASHBOARD');

    // Title
    const title = compiled.querySelector('.page-title');
    expect(title?.textContent).toContain('Operations & Sales Dashboard');

    // Phosphor icons present
    const phosphorIcons = compiled.querySelectorAll('i.ph');
    expect(phosphorIcons.length).toBeGreaterThan(0);

    // No legacy emojis in rendered text content
    const emojiRegex = /[🔄⚠️📦💰⚡📊✅🛑🔔🍳🛵❌🍽📋📈]/;
    expect(emojiRegex.test(compiled.textContent || '')).toBe(false);
  });
});
