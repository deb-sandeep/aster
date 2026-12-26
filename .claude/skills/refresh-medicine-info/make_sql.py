"""Turns info.json into update.sql, after checking it. See SKILL.md for the format.

The SQL only touches the tables chemical and composition. It is one transaction, and an unknown
medicine or chemical makes it fail: their IDs become NULL, which the columns refuse.
"""
import json
import sys
from decimal import Decimal

UNITS = ( 'MCG', 'MG', 'G', 'IU', 'PERCENT' )


def fail( message ):
    sys.exit( f'info.json: {message}' )


def fields( item, where, required, optional = () ):
    if not isinstance( item, dict ): fail( f'{where} must be an object' )
    for name in required:
        if name not in item: fail( f'{where} has no "{name}"' )
    for name in item:
        if name not in ( *required, *optional ): fail( f'{where} has an unknown "{name}"' )
    if not isinstance( item.get( 'replace', False ), bool ): fail( f'{where}: "replace" must be true or false' )


def text( value, where, longest ):
    if not isinstance( value, str ) or not value.strip(): fail( f'{where} must be a text' )
    value = value.strip()
    if len( value ) > longest: fail( f'{where} is longer than {longest} characters' )
    if '\\' in value or any( ord( c ) < 32 for c in value ): fail( f'{where} has a backslash or line break' )
    return "'" + value.replace( "'", "''" ) + "'"


def number( value, where, decimals, limit ):
    if isinstance( value, bool ) or not isinstance( value, ( int, Decimal ) ): fail( f'{where} must be a number' )
    value = Decimal( value )
    if not 0 < value < limit: fail( f'{where} is out of range' )
    if value != round( value, decimals ): fail( f'{where} has more than {decimals} decimals' )
    return format( value, 'f' )


def chemical_sql( item ):
    fields( item, 'A chemical', ( 'name', 'action', 'mechanism' ), ( 'replace', ) )
    name = text( item[ 'name' ], 'The name of a chemical', 150 )
    action = text( item[ 'action' ], f'action of {name}', 1000 )
    mechanism = text( item[ 'mechanism' ], f'mechanism of {name}', 1000 )
    # What is there stays, unless it is to be replaced
    if item.get( 'replace' ):
        change = 'action = VALUES( action ), mechanism = VALUES( mechanism )'
    else:
        change = 'action = COALESCE( action, VALUES( action ) ), mechanism = COALESCE( mechanism, VALUES( mechanism ) )'
    return ( f'INSERT INTO chemical ( name, action, mechanism )\nVALUES ( {name},\n         {action},\n         {mechanism} )\n'
             f'ON DUPLICATE KEY UPDATE {change} ;\n' )


def medicine_sql( item ):
    fields( item, 'A medicine', ( 'id', 'name', 'composition' ), ( 'replace', ) )
    name = text( item[ 'name' ], 'The name of a medicine', 100 )
    if type( item[ 'id' ] ) is not int or item[ 'id' ] < 1: fail( f'The id of {name} must be a whole number' )
    if not isinstance( item[ 'composition' ], list ) or not item[ 'composition' ]: fail( f'{name} has no composition' )
    # Both, because another database has other medicines with these IDs
    medicine = f"( SELECT id FROM medicine WHERE id = {item[ 'id' ]} AND name = {name} AND deleted_at IS NULL )"
    parts, seen = [], set()
    if item.get( 'replace' ):
        parts.append( f'DELETE FROM composition WHERE medicine_id = {medicine} ;\n' )
    for position, part in enumerate( item[ 'composition' ], 1 ):
        fields( part, f'A part of {name}', ( 'chemical', 'strength', 'unit' ), ( 'per', ) )
        chemical = text( part[ 'chemical' ], f'A chemical of {name}', 150 )
        if chemical.lower() in seen: fail( f'{name} has {chemical} twice' )
        seen.add( chemical.lower() )
        where = f'{chemical} in {name}'
        if part[ 'unit' ] not in UNITS: fail( f'{where}: the unit must be one of {", ".join( UNITS )}' )
        strength = number( part[ 'strength' ], f'{where}: strength', 4, 10 ** 8 )
        if part[ 'unit' ] == 'PERCENT':
            if part.get( 'per' ) is not None: fail( f'{where}: a strength in percent has no "per"' )
            per = 'NULL'
        else:
            per = number( part.get( 'per' ), f'{where}: per', 2, 10 ** 6 )
        parts.append( 'INSERT INTO composition ( medicine_id, chemical_id, strength, strength_unit, per_amount, position )\n'
                      f'VALUES ( {medicine},\n         ( SELECT id FROM chemical WHERE name = {chemical} ),\n'
                      f"         {strength}, '{part[ 'unit' ]}', {per}, {position} ) ;\n" )
    return '\n'.join( parts )


def main( source, target ):
    try:
        with open( source, encoding = 'utf-8' ) as file:
            info = json.load( file, parse_float = Decimal )
    except ( OSError, ValueError ) as e:
        fail( e )
    fields( info, 'The file', (), ( 'medicines', 'chemicals' ) )
    medicines, chemicals = info.get( 'medicines', [] ), info.get( 'chemicals', [] )
    if not isinstance( medicines, list ) or not isinstance( chemicals, list ): fail( 'both parts must be lists' )
    if not medicines and not chemicals: fail( 'there is nothing in it' )
    # Chemicals first: the compositions refer to them
    blocks = [ chemical_sql( c ) for c in chemicals ] + [ medicine_sql( m ) for m in medicines ]
    with open( target, 'w', encoding = 'utf-8' ) as file:
        file.write( 'START TRANSACTION ;\n\n' + '\n'.join( blocks ) + '\nCOMMIT ;\n' )


main( *sys.argv[ 1: ] )
