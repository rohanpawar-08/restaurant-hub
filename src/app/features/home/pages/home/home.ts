import { Component } from '@angular/core';
import { Hero } from '../../components/hero/hero';
import { Categories } from '../../components/categories/categories';
import { PopularDishes } from '../../components/popular-dishes/popular-dishes';
import { BrandStory } from '../../components/brand-story/brand-story';
import { ProductValues } from '../../components/product-values/product-values';
import { FinalCta } from '../../components/final-cta/final-cta';

@Component({
  selector: 'app-home',
  standalone: true,
  imports: [Hero, Categories, PopularDishes, BrandStory, ProductValues, FinalCta],
  templateUrl: './home.html',
  styleUrl: './home.scss',
})
export class Home {}