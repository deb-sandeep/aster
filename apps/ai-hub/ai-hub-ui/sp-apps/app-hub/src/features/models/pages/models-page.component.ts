import { Component, computed, inject, OnInit, signal } from '@angular/core' ;
import { AlertsDisplayComponent, choiceColumn, ColumnHeaderComponent, numberColumn,
         PageTitleComponent, PageToolbarComponent, TableView, textColumn,
         ToolbarActionComponent } from '@aster/client-core' ;
import { ConfirmDialogComponent } from '../../../shared/components/confirm-dialog.component' ;
import { Field, FormDialogComponent, FormValue } from '../../../shared/components/form-dialog.component' ;
import { ReferenceNameComponent } from '../../../shared/components/reference-name.component' ;
import { TierBadgeComponent } from '../../../shared/components/tier-badge.component' ;
import { VersionsDialogComponent } from '../../../shared/components/versions-dialog.component' ;
import { whyGatewayInactive, whyInactive } from '../../../shared/entities/activity' ;
import { CentralSetup, Gateway, Model } from '../../../shared/entities/hub' ;
import { parseJson, pretty, saveAsFile } from '../../../shared/entities/json' ;
import { named, TIER_NAMES } from '../../../shared/entities/words' ;
import { ModelsStore } from '../state/models.store' ;

interface Form {
  title:string ;
  fields:Field[] ;
  value:FormValue ;
  width?:number ;
  save:( value:FormValue ) => Promise<void> ;
}

interface Question {
  title:string ;
  text:string ;
  action:string ;
  run:() => Promise<unknown> ;
}

const NO_LIMIT = '0 for no limit' ;

const NAME:Field = {
  name: 'name',
  label: 'Name',
  type: 'text',
  required: true,
} ;

const LIMITS:Field[] = [
  {
    name: 'maxParallel',
    label: 'Requests at the same time',
    type: 'number',
    required: true,
    hint: NO_LIMIT,
    heading: 'Limits',
  },
  {
    name: 'rpm',
    label: 'Requests per minute',
    type: 'number',
    required: true,
    hint: NO_LIMIT,
  },
  {
    name: 'rpd',
    label: 'Requests per day, in UTC',
    type: 'number',
    required: true,
    hint: NO_LIMIT,
  },
] ;

const GATEWAY_TYPES:Record<Gateway['type'], string> = {
  OLLAMA: 'Ollama',
  OPENROUTER: 'OpenRouter',
  WHISPER: 'Whisper',
} ;

const GATEWAY_FIELDS:Field[] = [
  {
    name: 'type',
    label: 'Type',
    type: 'select',
    options: [
      { id: 'OLLAMA', label: 'Ollama' },
      { id: 'OPENROUTER', label: 'OpenRouter' },
      { id: 'WHISPER', label: 'Whisper: writes speech down' },
    ],
  },
  {
    name: 'url',
    label: 'Address',
    type: 'text',
    required: true,
  },
  {
    name: 'enabled',
    label: 'In use',
    type: 'check',
  },
  {
    name: 'cloud',
    label: 'In the cloud: requests leave the house',
    type: 'check',
  },
  ...LIMITS,
  {
    name: 'connectTimeoutSeconds',
    label: 'Seconds to wait for a connection',
    type: 'number',
    required: true,
    heading: 'When it can\'t be reached',
  },
  {
    name: 'cooldownSeconds',
    label: 'Seconds to hold it back after that',
    type: 'number',
    required: true,
  },
] ;

const NEW_GATEWAY:Gateway = {
  type: 'OLLAMA',
  url: 'http://localhost:11434',
  enabled: true,
  cloud: false,
  connectTimeoutSeconds: 5,
  cooldownSeconds: 60,
  maxParallel: 2,
  rpm: 0,
  rpd: 0,
} ;

const NEW_MODEL:FormValue = {
  name: '',
  modelId: null,
  displayName: null,
  enabled: true,
  cloud: false,
  maxParallel: 0,
  rpm: 0,
  rpd: 0,
  contextTokens: null,
  priceIn: null,
  priceOut: null,
  images: false,
  schema: true,
} ;

/** What can be used at all, for every application. */
@Component( {
  selector: 'models-page',
  imports: [ AlertsDisplayComponent, ColumnHeaderComponent, ConfirmDialogComponent, FormDialogComponent, PageTitleComponent,
             PageToolbarComponent, ReferenceNameComponent, TierBadgeComponent, ToolbarActionComponent, VersionsDialogComponent ],
  templateUrl: './models-page.component.html'
} )
export class ModelsPageComponent implements OnInit {

  protected store = inject( ModelsStore ) ;

  protected form = signal<Form | null>( null ) ;
  protected question = signal<Question | null>( null ) ;

  protected gateways = computed( () => named( this.store.setup().gateways ) ) ;
  protected models = computed( () => named( this.store.setup().models ) ) ;
  protected aliases = computed( () => named( this.store.setup().aliases ) ) ;

  protected gatewayTable = new TableView( () => this.shown( this.gateways(), g => g.value.enabled ), {
    name: textColumn( g => g.name ),
    address: textColumn( g => `${g.value.url} ${this.kindOf( g.value )}` ),
    state: choiceColumn( g => g.value.enabled ? 'In use' : 'Off' ),
    key: choiceColumn( g => this.hasKey( g.name ) ? 'Stored' : 'None' ),
    limits: textColumn( g => this.limits( g.value ) ),
  } ) ;
  protected modelTable = new TableView( () => this.shown( this.models(), m => this.isUsed( m.value ) ), {
    name: textColumn( m => `${m.name} ${m.value.displayName ?? ''}` ),
    gateway: choiceColumn( m => m.value.gateway ),
    aliases: textColumn( m => this.aliasesOf( m.name ).join( ' ' ) ),
    tier: choiceColumn( m => this.tierOf( m.name ) ),
    state: choiceColumn( m => this.stateOf( m.value ) ),
    abilities: textColumn( m => this.abilitiesOf( m.value ) ),
    price: numberColumn( m => m.value.price?.input, 'dollars in' ),
    limits: textColumn( m => this.limits( m.value ) ),
  } ) ;
  protected aliasTable = new TableView( () => this.shown( this.aliases(), a => this.why( a.value ) === null ), {
    name: textColumn( a => a.name ),
    model: textColumn( a => a.value ),
  } ) ;

  ngOnInit() {
    this.store.load() ;
    this.store.loadChoice() ;
  }

  private shown<T>( entries:T[], isUsed:( entry:T ) => boolean ):T[] {
    return this.store.hidesUnused() ? entries.filter( isUsed ) : entries ;
  }

  protected isUsed( m:Model ):boolean {
    return this.stateOf( m ) === 'In use' ;
  }

  // A model can't be used without its gateway
  protected stateOf( m:Model ):string {
    if( !m.enabled ) return 'Off' ;
    return this.whyGateway( m.gateway ) === null ? 'In use' : 'Gateway off' ;
  }

  protected why( model:string ):string | null {
    return whyInactive( this.store.setup(), model ) ;
  }

  protected whyGateway( name:string ):string | null {
    return whyGatewayInactive( this.store.setup(), name ) ;
  }

  protected whyEmpty( table:{ isFiltered():boolean }, all:unknown[] ):string {
    if( table.isFiltered() ) return 'Nothing matches the filters' ;
    return all.length > 0 ? 'Those that are not in use are hidden' : 'None yet' ;
  }

  protected hasKey( gateway:string ):boolean {
    return this.store.central()?.gatewaysWithKey.includes( gateway ) ?? false ;
  }

  protected kindOf( g:Gateway ):string {
    return `${GATEWAY_TYPES[ g.type ]}, ${g.cloud ? 'cloud' : 'local'}` ;
  }

  protected abilitiesOf( m:Model ):string {
    if( this.store.setup().gateways[ m.gateway ]?.type === 'WHISPER' ) return 'Speech' ;
    return `Text${m.images ? ', images' : ''}${m.schema ? ', schema' : ''}` ;
  }

  protected aliasesOf( model:string ):string[] {
    return this.aliases().filter( a => a.value === model ).map( a => a.name ) ;
  }

  private tierOf( model:string ):string | null {
    const tier = this.store.central()?.tiers?.[ model ] ;
    return tier ? TIER_NAMES[ tier ] : null ;
  }

  protected limits( x:Gateway | Model ):string {
    return [
      x.maxParallel > 0 ? `${x.maxParallel} at once` : '',
      x.rpm > 0 ? `${x.rpm} a minute` : '',
      x.rpd > 0 ? `${x.rpd} a day` : '',
    ].filter( t => t !== '' ).join( ', ' ) || 'None' ;
  }

  protected priceOf( m:Model ):string {
    return m.price ? `$${m.price.input ?? 0} / $${m.price.output ?? 0}` : '–' ;
  }

  // ---------------- Gateways ----------------

  protected editGateway( name:string | null ) {
    const gateway = name === null ? NEW_GATEWAY : this.store.setup().gateways[ name ] ;
    this.form.set( {
      title: name ?? 'New gateway',
      fields: name === null ? [ NAME, ...GATEWAY_FIELDS ] : GATEWAY_FIELDS,
      value: { ...gateway },
      save: ( { name: newName, ...values } ) => {
        const id = name ?? this.newName( newName, this.store.setup().gateways ) ;
        return this.change( {
          gateways: {
            ...this.store.setup().gateways,
            [ id ]: values as unknown as Gateway,
          },
        }, `Gateway ${id}` ) ;
      },
    } ) ;
  }

  protected editKey( gateway:string ) {
    this.form.set( {
      title: `Key for ${gateway}`,
      fields: [ {
        name: 'key',
        label: 'Key',
        type: 'password',
        hint: 'It is stored encrypted, and never shown again. Leave it empty to remove the key.',
      } ],
      value: { key: '' },
      save: value => this.store.saveKey( gateway, String( value[ 'key' ] ) ),
    } ) ;
  }

  protected removeGateway( name:string ) {
    const { [ name ]: _, ...gateways } = this.store.setup().gateways ;
    this.ask( `Remove ${name}`, 'Its models have to be removed first.', 'Remove',
              () => this.store.saveQuietly( { ...this.store.setup(), gateways }, `Gateway ${name} removed` ) ) ;
  }

  // ---------------- Models ----------------

  protected editModel( name:string | null ) {
    const model = name === null ? null : this.store.setup().models[ name ] ;
    const gateways = this.gateways().map( g => ( {
      id: g.name,
      label: g.name,
      inactive: this.whyGateway( g.name ),
    } ) ) ;
    this.form.set( {
      title: name ?? 'New model',
      fields: [
        ...( name === null ? [ {
          ...NAME,
          hint: 'What applications call it',
        } ] : [] ),
        {
          name: 'gateway',
          label: 'Gateway',
          type: 'select',
          options: gateways,
          hint: 'Models of a Whisper gateway write speech down, and nothing else. What is set below for text and images has no effect on them',
        },
        {
          name: 'modelId',
          label: 'Its name at the gateway',
          type: 'text',
          hint: 'Empty if that is the same. Test the gateway to see what it offers',
        },
        {
          name: 'displayName',
          label: 'Short name for these pages',
          type: 'text',
        },
        {
          name: 'enabled',
          label: 'In use',
          type: 'check',
        },
        {
          name: 'cloud',
          label: 'Runs in the cloud, although its gateway is local',
          type: 'check',
        },
        {
          name: 'images',
          label: 'Can read images',
          type: 'check',
          heading: 'What it can do',
        },
        {
          name: 'schema',
          label: 'Can be held to a JSON schema',
          type: 'check',
        },
        {
          name: 'contextTokens',
          label: 'Context, in tokens',
          type: 'number',
          hint: 'Empty to leave it to the gateway. Ollama loads a model again when this changes',
        },
        {
          name: 'priceIn',
          label: 'Dollars for a million tokens in',
          type: 'number',
          heading: 'Price',
          hint: 'A cloud model counts as free only if both are 0, and as paid if they are empty',
        },
        {
          name: 'priceOut',
          label: 'Dollars for a million tokens out',
          type: 'number',
        },
        ...LIMITS,
      ],
      value: model ? {
        ...model,
        priceIn: model.price?.input ?? null,
        priceOut: model.price?.output ?? null,
      } : {
        ...NEW_MODEL,
        gateway: gateways[ 0 ]?.id,
      },
      save: ( { name: newName, priceIn, priceOut, ...values } ) => {
        const id = name ?? this.newName( newName, this.store.setup().models ) ;
        const price = priceIn === null && priceOut === null ? null : {
          input: priceIn,
          output: priceOut,
        } ;
        const { price: _, ...rest } = values ;
        return this.change( {
          models: {
            ...this.store.setup().models,
            [ id ]: {
              ...rest,
              modelId: values[ 'modelId' ] || null,
              displayName: values[ 'displayName' ] || null,
              price,
            } as unknown as Model,
          },
        }, `Model ${id}` ) ;
      },
    } ) ;
  }

  protected removeModel( name:string ) {
    const { [ name ]: _, ...models } = this.store.setup().models ;
    this.ask( `Remove ${name}`, 'Its history stays. Switch it off instead if you may need it again.', 'Remove',
              () => this.store.saveQuietly( { ...this.store.setup(), models }, `Model ${name} removed` ) ) ;
  }

  // ---------------- Aliases ----------------

  protected editAlias( name:string | null ) {
    this.form.set( {
      title: name ?? 'New alias',
      fields: [
        ...( name === null ? [ NAME ] : [] ),
        {
          name: 'model',
          label: 'Stands for',
          type: 'select',
          options: this.models().map( m => ( {
            id: m.name,
            label: m.name,
            inactive: this.why( m.name ),
          } ) ),
        },
      ],
      value: {
        name: '',
        model: name === null ? this.models()[ 0 ]?.name : this.store.setup().aliases[ name ],
      },
      save: value => {
        const id = name ?? this.newName( value[ 'name' ], this.store.setup().aliases ) ;
        return this.change( {
          aliases: {
            ...this.store.setup().aliases,
            [ id ]: String( value[ 'model' ] ),
          },
        }, `Alias ${id}` ) ;
      },
    } ) ;
  }

  protected removeAlias( name:string ) {
    const { [ name ]: _, ...aliases } = this.store.setup().aliases ;
    this.ask( `Remove ${name}`, 'Applications that use it must name a model instead.', 'Remove',
              () => this.store.saveQuietly( { ...this.store.setup(), aliases }, `Alias ${name} removed` ) ) ;
  }

  // ---------------- All of it ----------------

  protected editJson() {
    this.form.set( {
      title: 'Gateways and models as JSON',
      width: 1100,
      fields: [ {
        name: 'json',
        label: 'Keys of gateways are not in it',
        type: 'json',
      } ],
      value: { json: pretty( this.store.setup() ) },
      save: value => this.store.save( parseJson<CentralSetup>( value[ 'json' ] ), 'As JSON' ),
    } ) ;
  }

  protected exportJson() {
    saveAsFile( 'ai-hub.models.ai.json', this.store.setup() ) ;
  }

  protected async answer( question:Question ) {
    this.question.set( null ) ;
    await question.run() ;
  }

  private ask( title:string, text:string, action:string, run:() => Promise<unknown> ) {
    this.question.set( {
      title,
      text,
      action,
      run,
    } ) ;
  }

  private change( part:Partial<CentralSetup>, note:string ):Promise<void> {
    return this.store.save( { ...this.store.setup(), ...part }, note ) ;
  }

  private newName( value:unknown, existing:Record<string, unknown> ):string {
    const name = String( value ?? '' ).trim() ;
    if( name in existing ) throw new Error( `There is already a ${name}` ) ;
    return name ;
  }
}
