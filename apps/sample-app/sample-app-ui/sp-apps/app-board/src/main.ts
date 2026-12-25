import { Alert, bootstrapAsterApp } from '@aster/client-core' ;
import { NotesPageComponent } from './features/notes/pages/notes-page.component' ;
import { NotesStore } from './features/notes/state/notes.store' ;

bootstrapAsterApp( {
  appId: 'sample-app',
  title: 'Sample > Board',
  menu: [
    { routePath: '/notes', iconName: 'journals', label: 'Notes' },
  ],
  routes: [
    { path: '', pathMatch: 'full', redirectTo: 'notes' },
    {
      path: 'notes',
      title: 'Notes',
      component: NotesPageComponent,
      providers: [ NotesStore, Alert.AlertService ],
    },
  ],
} ).catch( err => console.error( err ) ) ;
