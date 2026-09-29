import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable, catchError, tap, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  CustomerAddress,
  CreateAddressRequest,
  UpdateAddressRequest,
} from '../../shared/models/customer-address.model';

@Injectable({
  providedIn: 'root',
})
export class AddressService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiBaseUrl}/addresses`;

  private readonly addressesState = signal<CustomerAddress[]>([]);
  private readonly isLoadingState = signal<boolean>(false);
  private readonly errorState = signal<string | null>(null);

  /** Public Readonly Signals */
  readonly addresses = this.addressesState.asReadonly();
  readonly isLoading = this.isLoadingState.asReadonly();
  readonly error = this.errorState.asReadonly();

  /**
   * Load all saved addresses for the authenticated customer.
   */
  loadAddresses(): Observable<CustomerAddress[]> {
    this.isLoadingState.set(true);
    this.errorState.set(null);

    return this.http
      .get<CustomerAddress[]>(this.baseUrl, { withCredentials: true })
      .pipe(
        tap((list) => {
          this.addressesState.set(list || []);
          this.isLoadingState.set(false);
        }),
        catchError((err: HttpErrorResponse) => {
          this.isLoadingState.set(false);
          const message =
            err.error?.message ||
            (err.status === 401
              ? 'Please log in to view saved addresses.'
              : 'Failed to load saved addresses.');
          this.errorState.set(message);
          return throwError(() => new Error(message));
        })
      );
  }

  /**
   * Create a new saved delivery address.
   */
  createAddress(payload: CreateAddressRequest): Observable<CustomerAddress> {
    this.isLoadingState.set(true);
    this.errorState.set(null);

    return this.http
      .post<CustomerAddress>(this.baseUrl, payload, { withCredentials: true })
      .pipe(
        tap((created) => {
          if (created.isDefault) {
            this.addressesState.update((current) =>
              [created, ...current.map((a) => ({ ...a, isDefault: false }))]
            );
          } else {
            this.addressesState.update((current) => [...current, created]);
          }
          this.isLoadingState.set(false);
        }),
        catchError((err: HttpErrorResponse) => {
          this.isLoadingState.set(false);
          const message =
            err.error?.message ||
            (err.status === 400
              ? err.error?.message || 'Invalid address data.'
              : 'Failed to save address.');
          this.errorState.set(message);
          return throwError(() => new Error(message));
        })
      );
  }

  /**
   * Update an existing delivery address.
   */
  updateAddress(id: number, payload: UpdateAddressRequest): Observable<CustomerAddress> {
    this.isLoadingState.set(true);
    this.errorState.set(null);

    return this.http
      .put<CustomerAddress>(`${this.baseUrl}/${id}`, payload, { withCredentials: true })
      .pipe(
        tap((updated) => {
          this.addressesState.update((current) =>
            current.map((a) => {
              if (a.id === id) {
                return updated;
              }
              if (updated.isDefault) {
                return { ...a, isDefault: false };
              }
              return a;
            })
          );
          this.isLoadingState.set(false);
        }),
        catchError((err: HttpErrorResponse) => {
          this.isLoadingState.set(false);
          const message = err.error?.message || 'Failed to update address.';
          this.errorState.set(message);
          return throwError(() => new Error(message));
        })
      );
  }

  /**
   * Mark an address as the customer's default address.
   */
  setDefaultAddress(id: number): Observable<CustomerAddress> {
    this.isLoadingState.set(true);
    this.errorState.set(null);

    return this.http
      .put<CustomerAddress>(`${this.baseUrl}/${id}/default`, {}, { withCredentials: true })
      .pipe(
        tap((updatedDefault) => {
          this.addressesState.update((current) =>
            current.map((a) => ({
              ...a,
              isDefault: a.id === id,
            }))
          );
          this.isLoadingState.set(false);
        }),
        catchError((err: HttpErrorResponse) => {
          this.isLoadingState.set(false);
          const message = err.error?.message || 'Failed to set default address.';
          this.errorState.set(message);
          return throwError(() => new Error(message));
        })
      );
  }

  /**
   * Delete a saved address.
   */
  deleteAddress(id: number): Observable<void> {
    this.isLoadingState.set(true);
    this.errorState.set(null);

    return this.http
      .delete<void>(`${this.baseUrl}/${id}`, { withCredentials: true })
      .pipe(
        tap(() => {
          // After deleting, reload addresses to get authoritative promoted default
          this.loadAddresses().subscribe({
            error: () => {},
          });
        }),
        catchError((err: HttpErrorResponse) => {
          this.isLoadingState.set(false);
          const message = err.error?.message || 'Failed to delete address.';
          this.errorState.set(message);
          return throwError(() => new Error(message));
        })
      );
  }
}
