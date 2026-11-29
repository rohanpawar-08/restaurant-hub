import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-brand-story',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './brand-story.html',
  styleUrl: './brand-story.scss',
})
export class BrandStory {}
