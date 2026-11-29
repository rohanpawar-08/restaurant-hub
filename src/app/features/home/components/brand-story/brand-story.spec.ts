import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { BrandStory } from './brand-story';

describe('BrandStory Component', () => {
  let component: BrandStory;
  let fixture: ComponentFixture<BrandStory>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [BrandStory],
      providers: [provideRouter([])],
    }).compileComponents();

    fixture = TestBed.createComponent(BrandStory);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should render editorial heading and about link', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('.story-heading')?.textContent).toContain('A simpler way to order.');
    const link = compiled.querySelector('.story-link') as HTMLAnchorElement;
    expect(link?.textContent).toContain('About RestaurantHub');
    expect(link?.getAttribute('href')).toBe('/about');
  });
});
