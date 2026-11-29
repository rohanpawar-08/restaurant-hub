import { ComponentFixture, TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { Menu } from './menu';
import { FoodService } from '../../../../core/services/food.service';
import { RestaurantSettingsService } from '../../../../core/services/restaurant-settings.service';
import { environment } from '../../../../../environments/environment';

describe('Menu Component', () => {
  let component: Menu;
  let fixture: ComponentFixture<Menu>;
  let httpMock: HttpTestingController;

  const mockCategories = [
    { id: 1, name: 'Pizza', slug: 'pizza', active: true },
    { id: 2, name: 'Burgers', slug: 'burgers', active: true },
  ];

  const mockFoods = [
    {
      id: 1,
      name: 'Margherita Pizza',
      description: 'Cheesy tomato pizza',
      price: 250,
      rating: 4.8,
      image: null,
      veg: true,
      popular: true,
      available: true,
      categoryId: 1,
      categoryName: 'Pizza',
      categorySlug: 'pizza',
    },
    {
      id: 2,
      name: 'Cheeseburger Deluxe',
      description: 'Beef patty with cheddar',
      price: 350,
      rating: 4.5,
      image: null,
      veg: false,
      popular: true,
      available: true,
      categoryId: 2,
      categoryName: 'Burgers',
      categorySlug: 'burgers',
    },
    {
      id: 3,
      name: 'Farmhouse Pizza',
      description: 'Veggie loaded pizza',
      price: 300,
      rating: 4.9,
      image: null,
      veg: true,
      popular: false,
      available: true,
      categoryId: 1,
      categoryName: 'Pizza',
      categorySlug: 'pizza',
    },
  ];

  beforeEach(async () => {
    const mockSettingsService = {
      deliveryFee: signal(40),
      freeDeliveryThreshold: signal(500),
      currencySymbol: signal('₹'),
    };

    await TestBed.configureTestingModule({
      imports: [Menu],
      providers: [
        FoodService,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: RestaurantSettingsService, useValue: mockSettingsService },
      ],
    }).compileComponents();

    httpMock = TestBed.inject(HttpTestingController);

    fixture = TestBed.createComponent(Menu);
    component = fixture.componentInstance;

    // Flush initial requests initiated by FoodService
    httpMock.expectOne(`${environment.apiBaseUrl}/categories?activeOnly=true`).flush(mockCategories);
    httpMock.expectOne(`${environment.apiBaseUrl}/foods?activeOnly=true`).flush(mockFoods);

    fixture.detectChanges();
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should create menu component and display all items initially', () => {
    expect(component).toBeTruthy();
    expect(component.filteredFoods().length).toBe(3);
    expect(component.totalCount()).toBe(3);
  });

  it('should render editorial H1 "Choose your next dish.", overline "MENU", and NOT render "Gourmet Selection"', () => {
    const h1 = fixture.nativeElement.querySelector('.menu-title');
    expect(h1?.textContent?.trim()).toBe('Choose your next dish.');
    expect(fixture.nativeElement.textContent).not.toContain('Gourmet Selection');

    const overline = fixture.nativeElement.querySelector('.menu-overline');
    expect(overline?.textContent?.trim()).toBe('MENU');
  });

  it('should filter foods by category slug', () => {
    component.selectCategory('pizza');
    expect(component.filteredFoods().length).toBe(2);
    expect(component.filteredFoods().every((f) => f.categorySlug === 'pizza')).toBe(true);
  });

  it('should filter foods by dietary type (veg / non-veg)', () => {
    component.selectFoodType('veg');
    expect(component.filteredFoods().length).toBe(2);
    expect(component.filteredFoods().every((f) => f.isVeg)).toBe(true);

    component.selectFoodType('non-veg');
    expect(component.filteredFoods().length).toBe(1);
    expect(component.filteredFoods()[0].name).toBe('Cheeseburger Deluxe');
  });

  it('should filter foods by search term', () => {
    component.searchTerm.set('cheddar');
    expect(component.filteredFoods().length).toBe(1);
    expect(component.filteredFoods()[0].name).toBe('Cheeseburger Deluxe');
  });

  it('should render search input with placeholder "Search dishes", search icon, and text Clear button', () => {
    const searchInput = fixture.nativeElement.querySelector('.search-input') as HTMLInputElement;
    expect(searchInput).toBeTruthy();
    expect(searchInput.placeholder).toBe('Search dishes');

    const searchIcon = fixture.nativeElement.querySelector('.search-icon');
    expect(searchIcon).toBeTruthy();
    expect(searchIcon.classList.contains('ph-magnifying-glass')).toBe(true);
    expect(searchIcon.getAttribute('aria-hidden')).toBe('true');

    component.searchTerm.set('Pizza');
    fixture.detectChanges();

    const clearBtn = fixture.nativeElement.querySelector('.search-clear-btn');
    expect(clearBtn).toBeTruthy();
    expect(clearBtn.textContent.trim()).toBe('Clear');
  });

  it('should render category names dynamically without icons or emojis', () => {
    const categoryBtns = fixture.nativeElement.querySelectorAll('.category-btn');
    expect(categoryBtns.length).toBe(3);
    expect(categoryBtns[0].textContent.trim()).toBe('All dishes');
    expect(categoryBtns[1].textContent.trim()).toBe('Pizza');
    expect(categoryBtns[2].textContent.trim()).toBe('Burgers');
    expect(fixture.nativeElement.querySelector('.pill-icon')).toBeNull();
  });

  it('should expose only customer-appropriate sort options in visible UI dropdown', () => {
    const select = fixture.nativeElement.querySelector('#menu-sort') as HTMLSelectElement;
    expect(select).toBeTruthy();

    const options = Array.from(select.querySelectorAll('option')).map((o) => o.value);
    expect(options).toEqual(['recommended', 'price-asc', 'price-desc']);
    expect(options).not.toContain('rating-desc');

    const caret = fixture.nativeElement.querySelector('.sort-caret');
    expect(caret).toBeTruthy();
    expect(caret.classList.contains('ph-caret-down')).toBe(true);
    expect(caret.getAttribute('aria-hidden')).toBe('true');
  });

  it('should sort foods by price and preserve internal rating comparator on component', () => {
    // Price low to high
    component.sortOption.set('price-asc');
    const ascPrices = component.filteredFoods().map((f) => f.price);
    expect(ascPrices).toEqual([250, 300, 350]);

    // Price high to low
    component.sortOption.set('price-desc');
    const descPrices = component.filteredFoods().map((f) => f.price);
    expect(descPrices).toEqual([350, 300, 250]);

    // Internal rating comparator preserved on component class
    component.sortOption.set('rating-desc');
    const descRatings = component.filteredFoods().map((f) => f.rating);
    expect(descRatings).toEqual([4.9, 4.8, 4.5]);
  });

  it('should reset all active filters', () => {
    component.selectCategory('pizza');
    component.selectFoodType('veg');
    component.searchTerm.set('Margherita');
    component.sortOption.set('price-desc');

    expect(component.hasActiveFilters()).toBe(true);

    component.resetAllFilters();

    expect(component.selectedCategory()).toBe('all');
    expect(component.foodType()).toBe('all');
    expect(component.searchTerm()).toBe('');
    expect(component.sortOption()).toBe('recommended');
    expect(component.hasActiveFilters()).toBe(false);
    expect(component.filteredFoods().length).toBe(3);
  });

  it('should render result count and allow clearing filters on zero results', () => {
    const resultsCount = fixture.nativeElement.querySelector('.results-count');
    expect(resultsCount.textContent).toContain('Showing 3 dishes');

    component.searchTerm.set('NonExistentFoodQuery');
    fixture.detectChanges();

    const zeroResultsState = fixture.nativeElement.querySelector('.zero-results-state');
    expect(zeroResultsState).toBeTruthy();
    expect(zeroResultsState.textContent).toContain('No dishes found.');
    expect(zeroResultsState.querySelector('.state-icon .ph-magnifying-glass')).toBeTruthy();

    const clearFiltersBtn = zeroResultsState.querySelector('.btn-clear-filters') as HTMLButtonElement;
    clearFiltersBtn.click();
    fixture.detectChanges();

    expect(component.filteredFoods().length).toBe(3);
  });

  it('should render loading skeleton cards when isLoading is true', () => {
    const foodService = TestBed.inject(FoodService);
    (foodService as any).loadingState.set(true);
    fixture.detectChanges();

    const loadingWrapper = fixture.nativeElement.querySelector('.loading-state-wrapper');
    expect(loadingWrapper).toBeTruthy();
    expect(fixture.nativeElement.querySelectorAll('.dish-skeleton').length).toBe(6);

    // Reset back
    (foodService as any).loadingState.set(false);
    fixture.detectChanges();
  });

  it('should render error state with retry button when errorMessage is present', () => {
    const foodService = TestBed.inject(FoodService);
    (foodService as any).errorState.set("We couldn't load the menu right now.");
    fixture.detectChanges();

    const errorState = fixture.nativeElement.querySelector('.error-state');
    expect(errorState).toBeTruthy();
    expect(errorState.textContent).toContain("We couldn't load the menu.");
    expect(errorState.querySelector('.state-icon .ph-warning-circle')).toBeTruthy();

    const retryBtn = errorState.querySelector('.btn-retry');
    expect(retryBtn).toBeTruthy();
    expect(retryBtn.textContent.trim()).toBe('Try again');

    // Reset back
    (foodService as any).errorState.set(null);
    fixture.detectChanges();
  });

  it('should render empty state when no foods are available in database', () => {
    const foodService = TestBed.inject(FoodService);
    (foodService as any).foodsState.set([]);
    fixture.detectChanges();

    const emptyState = fixture.nativeElement.querySelector('.empty-state');
    expect(emptyState).toBeTruthy();
    expect(emptyState.textContent).toContain('No menu items available.');
    expect(emptyState.querySelector('.state-icon .ph-fork-knife')).toBeTruthy();
  });
});
