import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FoodCard } from './food-card';
import { CartService } from '../../../core/services/cart.service';
import { Food } from '../../models/food.model';

describe('FoodCard Component', () => {
  let component: FoodCard;
  let fixture: ComponentFixture<FoodCard>;
  let cartService: CartService;

  const mockAvailableFood: Food = {
    id: '1',
    name: 'Margherita Pizza',
    description: 'Fresh basil and mozzarella',
    category: 'Pizza',
    categorySlug: 'pizza',
    price: 299,
    rating: 4.8,
    image: 'pizza.jpg',
    isVeg: true,
    isPopular: true,
    isAvailable: true,
  };

  const mockUnavailableFood: Food = {
    id: '2',
    name: 'Truffle Pasta',
    description: 'Creamy pasta with black truffles',
    category: 'Pasta',
    categorySlug: 'pasta',
    price: 450,
    rating: 4.9,
    image: 'pasta.jpg',
    isVeg: false,
    isPopular: false,
    isAvailable: false,
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [FoodCard],
      providers: [CartService],
    }).compileComponents();

    cartService = TestBed.inject(CartService);
  });

  it('should create and render available food item with Add button enabled', () => {
    fixture = TestBed.createComponent(FoodCard);
    fixture.componentRef.setInput('food', mockAvailableFood);
    component = fixture.componentInstance;
    fixture.detectChanges();

    expect(component).toBeTruthy();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Margherita Pizza');
    expect(compiled.textContent).toContain('Add');

    const addBtn = compiled.querySelector('.btn-add') as HTMLButtonElement;
    expect(addBtn.disabled).toBe(false);
  });

  it('should render unavailable food item with Sold out text and disabled button', () => {
    fixture = TestBed.createComponent(FoodCard);
    fixture.componentRef.setInput('food', mockUnavailableFood);
    component = fixture.componentInstance;
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.textContent).toContain('Sold out');

    const soldOutBtn = compiled.querySelector('.btn-sold-out') as HTMLButtonElement;
    expect(soldOutBtn).toBeTruthy();
    expect(soldOutBtn.disabled).toBe(true);
  });

  it('should render dietary marker with correct veg/non-veg class', () => {
    fixture = TestBed.createComponent(FoodCard);
    fixture.componentRef.setInput('food', mockAvailableFood);
    fixture.detectChanges();

    const vegMarker = fixture.nativeElement.querySelector('.diet-marker.veg');
    expect(vegMarker).toBeTruthy();

    fixture.componentRef.setInput('food', mockUnavailableFood);
    fixture.detectChanges();

    const nonVegMarker = fixture.nativeElement.querySelector('.diet-marker.non-veg');
    expect(nonVegMarker).toBeTruthy();
  });

  it('should add item to cart on clicking Add for available food', () => {
    const addSpy = vi.spyOn(cartService, 'addToCart');

    fixture = TestBed.createComponent(FoodCard);
    fixture.componentRef.setInput('food', mockAvailableFood);
    component = fixture.componentInstance;
    fixture.detectChanges();

    const addBtn = fixture.nativeElement.querySelector('.btn-add') as HTMLButtonElement;
    addBtn.click();

    expect(addSpy).toHaveBeenCalledWith(mockAvailableFood);
    expect(component.isAdded()).toBe(true);
  });

  it('should render food image and fallback to neutral text on image error', () => {
    const mediaFood: Food = {
      ...mockAvailableFood,
      image: '/media/food/pizza.jpg',
    };

    fixture = TestBed.createComponent(FoodCard);
    fixture.componentRef.setInput('food', mediaFood);
    component = fixture.componentInstance;
    fixture.detectChanges();

    const compiled = fixture.nativeElement as HTMLElement;
    const img = compiled.querySelector('.food-img') as HTMLImageElement;
    expect(img).toBeTruthy();
    expect(img.getAttribute('src')).toBe('/media/food/pizza.jpg');

    // Simulate broken image error
    component.onImageError();
    fixture.detectChanges();

    expect(compiled.querySelector('.food-img')).toBeFalsy();
    expect(compiled.querySelector('.image-fallback')).toBeTruthy();
    expect(compiled.textContent).toContain('Image unavailable');
  });
});
