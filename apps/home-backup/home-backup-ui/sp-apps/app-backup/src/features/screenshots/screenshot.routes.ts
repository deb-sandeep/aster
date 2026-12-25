import { Route } from '@angular/router' ;
import { Alert } from '@aster/client-core' ;
import { MonthPageComponent } from './pages/month-page.component' ;
import { ScreenshotsPageComponent } from './pages/screenshots-page.component' ;
import { WeekPageComponent } from './pages/week-page.component' ;
import { ScreenshotsStore } from './state/screenshots.store' ;

export function screenshotRoutes( path:string ):Route {
  return {
    path,
    providers: [ ScreenshotsStore, Alert.AlertService ],
    children: [
      { path: '', title: 'Screenshots', component: ScreenshotsPageComponent },
      { path: ':month', title: 'Screenshots', component: MonthPageComponent },
      { path: ':month/week/:week', title: 'Screenshots', component: WeekPageComponent },
    ],
  } ;
}
