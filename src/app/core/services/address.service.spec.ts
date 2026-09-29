import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AddressService } from './address.service';
import { CustomerAddress, CreateAddressRequest, UpdateAddressRequest } from '../../shared/models/customer-address.model';
import { environment } from '../../../environments/environment';

describe('AddressService', () => {
  let service: AddressService;
  let httpMock: HttpTestingController;
  const baseUrl = `${environment.apiBaseUrl}/addresses`;

  const mockAddress1: CustomerAddress = {
    id: 1,
    label: 'Home',
    recipientName: 'Rohan Pawar',
    recipientPhone: '9876543210',
    addressLine1: 'Flat 101, Green Heights',
    addressLine2: null,
    landmark: 'Near Park',
    city: 'Pune',
    state: 'Maharashtra',
    pincode: '411001',
    isDefault: true,
    createdAt: '2026-09-29T10:00:00Z',
    updatedAt: '2026-09-29T10:00:00Z',
  };

  const mockAddress2: CustomerAddress = {
    id: 2,
    label: 'Work',
    recipientName: 'Rohan Pawar',
    recipientPhone: '9876543210',
    addressLine1: 'Tech Park, Tower A',
    addressLine2: null,
    landmark: null,
    city: 'Pune',
    state: 'Maharashtra',
    pincode: '411057',
    isDefault: false,
    createdAt: '2026-09-29T10:05:00Z',
    updatedAt: '2026-09-29T10:05:00Z',
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        AddressService,
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });

    service = TestBed.inject(AddressService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('loadAddresses: fetches customer addresses and sets signal', () => {
    service.loadAddresses().subscribe((addresses) => {
      expect(addresses.length).toBe(2);
      expect(addresses[0].label).toBe('Home');
      expect(addresses[0].isDefault).toBe(true);
    });

    const req = httpMock.expectOne(baseUrl);
    expect(req.request.method).toBe('GET');
    req.flush([mockAddress1, mockAddress2]);

    expect(service.addresses().length).toBe(2);
    expect(service.addresses()[0].id).toBe(1);
  });

  it('createAddress: creates new address and updates signal', () => {
    const payload: CreateAddressRequest = {
      label: 'Other',
      recipientName: 'Rohan Pawar',
      recipientPhone: '9876543210',
      addressLine1: 'Club House Road',
      city: 'Pune',
      state: 'Maharashtra',
      pincode: '411001',
      isDefault: false,
    };

    const created: CustomerAddress = {
      ...payload,
      id: 3,
      createdAt: '2026-09-29T10:10:00Z',
      updatedAt: '2026-09-29T10:10:00Z',
      isDefault: false,
    };

    service.createAddress(payload).subscribe((res) => {
      expect(res.id).toBe(3);
    });

    const req = httpMock.expectOne(baseUrl);
    expect(req.request.method).toBe('POST');
    expect(req.request.body.label).toBe('Other');
    req.flush(created);

    expect(service.addresses().length).toBe(1);
    expect(service.addresses()[0].id).toBe(3);
  });

  it('updateAddress: updates existing address in signal', () => {
    // preload
    service.loadAddresses().subscribe();
    httpMock.expectOne(baseUrl).flush([mockAddress1, mockAddress2]);

    const updatePayload: UpdateAddressRequest = {
      label: 'Home Renovated',
      recipientName: 'Rohan Pawar',
      recipientPhone: '9876543210',
      addressLine1: 'Flat 101, New Wing',
      city: 'Pune',
      state: 'Maharashtra',
      pincode: '411001',
      isDefault: true,
    };

    const updated: CustomerAddress = {
      ...mockAddress1,
      label: 'Home Renovated',
      addressLine1: 'Flat 101, New Wing',
    };

    service.updateAddress(1, updatePayload).subscribe((res) => {
      expect(res.label).toBe('Home Renovated');
    });

    const req = httpMock.expectOne(`${baseUrl}/1`);
    expect(req.request.method).toBe('PUT');
    req.flush(updated);

    const found = service.addresses().find((a) => a.id === 1);
    expect(found?.label).toBe('Home Renovated');
  });

  it('setDefaultAddress: calls PUT /api/v1/addresses/{id}/default and updates isDefault', () => {
    service.loadAddresses().subscribe();
    httpMock.expectOne(baseUrl).flush([mockAddress1, mockAddress2]);

    const updatedDefault: CustomerAddress = {
      ...mockAddress2,
      isDefault: true,
    };

    service.setDefaultAddress(2).subscribe();

    const req = httpMock.expectOne(`${baseUrl}/2/default`);
    expect(req.request.method).toBe('PUT');
    req.flush(updatedDefault);

    expect(service.addresses().find((a) => a.id === 2)?.isDefault).toBe(true);
    expect(service.addresses().find((a) => a.id === 1)?.isDefault).toBe(false);
  });

  it('deleteAddress: deletes address via DELETE /api/v1/addresses/{id}', () => {
    service.deleteAddress(1).subscribe();

    const delReq = httpMock.expectOne(`${baseUrl}/1`);
    expect(delReq.request.method).toBe('DELETE');
    delReq.flush(null);

    // Triggers reload
    const reloadReq = httpMock.expectOne(baseUrl);
    expect(reloadReq.request.method).toBe('GET');
    reloadReq.flush([mockAddress2]);
  });
});
