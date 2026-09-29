package com.restauranthub.admin;

import com.restauranthub.admin.dto.DashboardAnalyticsResponse;
import com.restauranthub.admin.dto.DashboardSummaryResponse;
import com.restauranthub.admin.dto.RecentOrderData;
import com.restauranthub.admin.dto.SalesReportResponse;
import com.restauranthub.common.exception.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST Controller exposing operational metrics and sales reports for the administrative dashboard.
 *
 * Base Route: /api/v1/admin/dashboard
 * Protected by Spring Security with ROLE_ADMIN.
 */
@Tag(name = "Admin Dashboard", description = "Administrative metrics, analytics, and sales reports")
@RestController
@RequestMapping("/api/v1/admin")
public class AdminDashboardController {

    private final AdminDashboardService adminDashboardService;
    private final AdminAnalyticsService adminAnalyticsService;

    public AdminDashboardController(AdminDashboardService adminDashboardService,
                                     AdminAnalyticsService adminAnalyticsService) {
        this.adminDashboardService = adminDashboardService;
        this.adminAnalyticsService = adminAnalyticsService;
    }

    /**
     * GET /api/v1/admin/dashboard/summary - Legacy dashboard summary (preserved for compatibility).
     */
    @Operation(summary = "Get dashboard metrics summary", description = "Retrieves live operational metrics including order counts, revenue, and active menu items (Requires ROLE_ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dashboard summary retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Full authentication required",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Access denied (Requires ROLE_ADMIN)",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/dashboard/summary")
    public ResponseEntity<DashboardSummaryResponse> getDashboardSummary() {
        DashboardSummaryResponse summary = adminDashboardService.getDashboardSummary();
        return ResponseEntity.ok(summary);
    }

    /**
     * GET /api/v1/admin/dashboard/analytics - Enhanced dashboard analytics with today's revenue and metrics.
     */
    @Operation(summary = "Get dashboard analytics", description = "Retrieves timezone-aware today's metrics including revenue, active orders, average order value (Requires ROLE_ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dashboard analytics retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Full authentication required",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Access denied (Requires ROLE_ADMIN)",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/dashboard/analytics")
    public ResponseEntity<DashboardAnalyticsResponse> getDashboardAnalytics() {
        DashboardAnalyticsResponse analytics = adminAnalyticsService.getDashboardAnalytics();
        return ResponseEntity.ok(analytics);
    }

    /**
     * GET /api/v1/admin/dashboard/recent-orders - Recent orders for dashboard display.
     */
    @Operation(summary = "Get recent orders", description = "Retrieves the 10 most recent orders for dashboard quick view (Requires ROLE_ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Recent orders retrieved successfully"),
            @ApiResponse(responseCode = "403", description = "Access denied (Requires ROLE_ADMIN)",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/dashboard/recent-orders")
    public ResponseEntity<List<RecentOrderData>> getRecentOrders() {
        List<RecentOrderData> recentOrders = adminAnalyticsService.getRecentOrders();
        return ResponseEntity.ok(recentOrders);
    }

    /**
     * GET /api/v1/admin/reports/sales - Sales report for a specified date range.
     */
    @Operation(summary = "Get sales report", description = "Generates a sales report with daily trend and top selling items for the specified date range (Requires ROLE_ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sales report generated successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid date range",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Access denied (Requires ROLE_ADMIN)",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/reports/sales")
    public ResponseEntity<SalesReportResponse> getSalesReport(
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        SalesReportResponse report = adminAnalyticsService.getSalesReport(from, to);
        return ResponseEntity.ok(report);
    }
}

