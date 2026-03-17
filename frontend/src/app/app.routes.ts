import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'farmaci' },
  {
    path: 'magazzino',
    loadComponent: () => import('./features/stock/stock.component').then((m) => m.StockComponent),
  },
  {
    path: 'farmaci',
    loadComponent: () => import('./features/drugs/drug-catalog.component').then((m) => m.DrugCatalogComponent),
  },
];
