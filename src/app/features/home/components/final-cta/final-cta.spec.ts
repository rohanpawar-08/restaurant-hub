import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { FinalCta } from './final-cta';

describe('FinalCta Component', () => {
  let component: FinalCta;
  let fixture: ComponentFixture<FinalCta>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [FinalCta],
      providers: [provideRouter([])],
    }).compileComponents();

    fixture = TestBed.createComponent(FinalCta);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should render heading, copy, and explore menu button routing to /menu', () => {
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('.cta-heading')?.textContent).toContain('Your next meal starts here.');
    expect(compiled.querySelector('.cta-copy')?.textContent).toContain('Explore the menu and choose your next meal.');

    const btn = compiled.querySelector('.cta-btn') as HTMLAnchorElement;
    expect(btn?.textContent).toContain('Explore menu');
    expect(btn?.getAttribute('href')).toBe('/menu');
  });
});
