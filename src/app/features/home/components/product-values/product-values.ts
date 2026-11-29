import { Component } from '@angular/core';

interface ProductValue {
  step: string;
  title: string;
  description: string;
}

@Component({
  selector: 'app-product-values',
  standalone: true,
  imports: [],
  templateUrl: './product-values.html',
  styleUrl: './product-values.scss',
})
export class ProductValues {
  readonly values: ProductValue[] = [
    {
      step: '01',
      title: 'Clear menu & pricing',
      description: 'See dish details and pricing before you place the order.',
    },
    {
      step: '02',
      title: 'Simple ordering',
      description: 'Move from menu to cart and delivery details without unnecessary steps.',
    },
    {
      step: '03',
      title: 'Order progress',
      description: 'Check the current status of your order after confirmation.',
    },
  ];
}
