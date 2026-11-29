import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ProductValues } from './product-values';

describe('ProductValues Component', () => {
  let component: ProductValues;
  let fixture: ComponentFixture<ProductValues>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ProductValues],
    }).compileComponents();

    fixture = TestBed.createComponent(ProductValues);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should render section heading and 3 product values', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('.values-heading')?.textContent).toContain('Built around the order.');

    const items = compiled.querySelectorAll('.value-item');
    expect(items.length).toBe(3);
    expect(compiled.textContent).toContain('01');
    expect(compiled.textContent).toContain('Clear menu & pricing');
    expect(compiled.textContent).toContain('02');
    expect(compiled.textContent).toContain('Simple ordering');
    expect(compiled.textContent).toContain('03');
    expect(compiled.textContent).toContain('Order progress');
  });
});
