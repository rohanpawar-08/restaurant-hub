import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AdminService } from '../../../../core/services/admin.service';

function toISODateString(d: Date): string {
  const year = d.getFullYear();
  const month = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

@Component({
  selector: 'app-admin-dashboard',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.scss',
})
export class Dashboard implements OnInit {
  private readonly adminService = inject(AdminService);

  // Core signals from AdminService
  readonly summary = this.adminService.dashboardSummary;
  readonly analytics = this.adminService.dashboardAnalytics;
  readonly recentOrders = this.adminService.recentOrders;
  readonly salesReport = this.adminService.salesReport;
  readonly isLoading = this.adminService.isLoading;
  readonly error = this.adminService.error;

  // Local reporting state
  readonly selectedPreset = signal<'today' | '7days' | '30days' | 'custom'>('7days');
  readonly customFrom = signal<string>('');
  readonly customTo = signal<string>('');
  readonly dateRangeError = signal<string | null>(null);

  // Computed metrics for sales trend visualization
  readonly maxTrendRevenue = computed(() => {
    const trend = this.salesReport()?.dailyTrend ?? [];
    if (trend.length === 0) return 0;
    return Math.max(...trend.map((t) => Number(t.revenue) || 0), 1);
  });

  readonly topSellingItemsList = computed(() => {
    const items = this.salesReport()?.topSellingItems ?? [];
    return items.slice(0, 5);
  });

  readonly recentOrdersList = computed(() => {
    const orders = this.recentOrders() ?? [];
    return orders.slice(0, 5);
  });

  ngOnInit(): void {
    const today = new Date();
    const sevenDaysAgo = new Date();
    sevenDaysAgo.setDate(today.getDate() - 6);

    this.customTo.set(toISODateString(today));
    this.customFrom.set(toISODateString(sevenDaysAgo));

    this.refreshAll();
  }

  refreshAll(): void {
    this.adminService.getDashboardSummary().subscribe({ error: () => {} });
    this.adminService.getDashboardAnalytics().subscribe({ error: () => {} });
    this.adminService.getRecentOrders().subscribe({ error: () => {} });
    this.loadSalesReport();
  }

  applyPreset(preset: 'today' | '7days' | '30days'): void {
    this.selectedPreset.set(preset);
    this.dateRangeError.set(null);

    const today = new Date();
    const toStr = toISODateString(today);
    let fromStr = toStr;

    if (preset === '7days') {
      const past = new Date();
      past.setDate(today.getDate() - 6);
      fromStr = toISODateString(past);
    } else if (preset === '30days') {
      const past = new Date();
      past.setDate(today.getDate() - 29);
      fromStr = toISODateString(past);
    }

    this.customFrom.set(fromStr);
    this.customTo.set(toStr);
    this.loadSalesReport();
  }

  applyCustomRange(): void {
    const from = this.customFrom();
    const to = this.customTo();

    if (!from || !to) {
      this.dateRangeError.set('Please select both start and end dates.');
      return;
    }

    if (from > to) {
      this.dateRangeError.set('Start date cannot be after end date.');
      return;
    }

    const fromDate = new Date(from);
    const toDate = new Date(to);
    const diffDays = Math.ceil(
      Math.abs(toDate.getTime() - fromDate.getTime()) / (1000 * 60 * 60 * 24)
    );

    if (diffDays > 365) {
      this.dateRangeError.set('Date range cannot exceed 365 days.');
      return;
    }

    this.selectedPreset.set('custom');
    this.dateRangeError.set(null);
    this.loadSalesReport();
  }

  loadSalesReport(): void {
    const from = this.customFrom();
    const to = this.customTo();
    if (from && to) {
      this.adminService.getSalesReport(from, to).subscribe({ error: () => {} });
    }
  }

  // Formatting helpers
  formatCurrency(value?: number | string | null): string {
    if (value === null || value === undefined || isNaN(Number(value))) {
      return '₹0.00';
    }
    const num = Number(value);
    return `₹${num.toLocaleString('en-IN', {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    })}`;
  }

  formatDate(dateStr?: string): string {
    if (!dateStr) return '—';
    try {
      const d = new Date(dateStr);
      return d.toLocaleDateString('en-IN', {
        day: 'numeric',
        month: 'short',
      });
    } catch {
      return dateStr;
    }
  }

  formatDateTime(dateTimeStr?: string): string {
    if (!dateTimeStr) return '—';
    try {
      const d = new Date(dateTimeStr);
      return d.toLocaleDateString('en-IN', {
        day: 'numeric',
        month: 'short',
        hour: '2-digit',
        minute: '2-digit',
      });
    } catch {
      return dateTimeStr;
    }
  }

  getTrendBarHeight(revenue: number): number {
    const max = this.maxTrendRevenue();
    if (max <= 0) return 4;
    const pct = Math.round((revenue / max) * 100);
    return Math.max(pct, 4); // Minimum visible bar height
  }

  getStatusBadgeClass(status?: string): string {
    switch (status?.toUpperCase()) {
      case 'CONFIRMED':
        return 'badge-confirmed';
      case 'PREPARING':
        return 'badge-preparing';
      case 'READY':
        return 'badge-ready';
      case 'OUT_FOR_DELIVERY':
        return 'badge-delivery';
      case 'DELIVERED':
        return 'badge-delivered';
      case 'CANCELLED':
        return 'badge-cancelled';
      default:
        return 'badge-default';
    }
  }
}
