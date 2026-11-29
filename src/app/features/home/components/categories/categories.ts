import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FoodService } from '../../../../core/services/food.service';

@Component({
  selector: 'app-categories',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './categories.html',
  styleUrl: './categories.scss',
})
export class Categories {
  private readonly foodService = inject(FoodService);

  readonly categories = this.foodService.categories;
  readonly isLoading = this.foodService.isLoading;
  readonly errorMessage = this.foodService.errorMessage;

  retry(): void {
    this.foodService.retry();
  }

  /**
   * Maps a category to an appropriate Phosphor Regular icon class name.
   * Ensures raw emoji/API icons are never rendered.
   */
  iconForCategory(category: { name?: string; slug?: string } | string): string {
    const raw = typeof category === 'string' ? category : `${category.slug || ''} ${category.name || ''}`;
    const normalized = raw.toLowerCase().trim();

    if (normalized.includes('pizza')) return 'ph-pizza';
    if (normalized.includes('burger')) return 'ph-hamburger';
    if (normalized.includes('beverage') || normalized.includes('drink') || normalized.includes('coffee') || normalized.includes('tea')) return 'ph-coffee';
    if (normalized.includes('pasta') || normalized.includes('noodle') || normalized.includes('spaghetti')) return 'ph-bowl-food';
    if (normalized.includes('biryani') || normalized.includes('rice')) return 'ph-bowl-steam';
    if (normalized.includes('salad') || normalized.includes('leaf') || normalized.includes('veg')) return 'ph-leaf';
    if (normalized.includes('dessert') || normalized.includes('cake') || normalized.includes('sweet') || normalized.includes('pastry')) return 'ph-cake';
    if (normalized.includes('special') || normalized.includes('featured') || normalized.includes('chef')) return 'ph-sparkle';
    if (normalized.includes('starter') || normalized.includes('appetizer') || normalized.includes('snack')) return 'ph-cooking-pot';
    if (normalized.includes('soup')) return 'ph-bowl-steam';

    // Neutral fallback
    return 'ph-fork-knife';
  }
}
