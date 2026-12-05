"""Streaming structural check for pbf_to_overpass.py output (one way per line)."""
import json
import math
from pathlib import Path
import sys

SOUTH, WEST, NORTH, EAST = 12.80, 77.35, 13.25, 77.85

def validate(path, expected):
    seen = set()
    count = 0
    previous_comma = False
    closed = False
    with Path(path).open('r', encoding='utf-8') as stream:
        if stream.readline().strip() != '{"elements":[':
            raise ValueError('Unexpected opening; file is not in converter format')
        for line_number, line in enumerate(stream, start=2):
            text = line.strip()
            if not text:
                continue
            if closed:
                raise ValueError(f'Extra content after closing at line {line_number}')
            if text == ']}':
                if previous_comma:
                    raise ValueError('Trailing comma before closing')
                closed = True
                continue
            if count and not previous_comma:
                raise ValueError(f'Missing comma before line {line_number}')
            previous_comma = text.endswith(',')
            if previous_comma:
                text = text[:-1]
            way = json.loads(text)
            if not isinstance(way, dict) or way.get('type') != 'way':
                raise ValueError(f'Invalid way at line {line_number}')
            way_id = way.get('id')
            if type(way_id) is not int or way_id <= 0 or way_id in seen:
                raise ValueError(f'Invalid or duplicate way ID at line {line_number}')
            seen.add(way_id)
            nodes, geometry, tags = way.get('nodes'), way.get('geometry'), way.get('tags')
            if (not isinstance(nodes, list) or not isinstance(geometry, list)
                    or len(nodes) < 2 or len(nodes) != len(geometry)):
                raise ValueError(f'Invalid node/geometry arrays for way {way_id}')
            if not isinstance(tags, dict) or not isinstance(tags.get('highway'), str) or not tags['highway']:
                raise ValueError(f'Missing highway tag for way {way_id}')
            inside = False
            for node_id, coord in zip(nodes, geometry):
                if type(node_id) is not int or node_id <= 0 or not isinstance(coord, dict):
                    raise ValueError(f'Invalid node for way {way_id}')
                lat, lon = coord.get('lat'), coord.get('lon')
                if (type(lat) not in (int, float) or type(lon) not in (int, float)
                        or not math.isfinite(lat) or not math.isfinite(lon)
                        or not (-90 <= lat <= 90 and -180 <= lon <= 180)):
                    raise ValueError(f'Invalid coordinate for way {way_id}')
                inside |= SOUTH <= lat <= NORTH and WEST <= lon <= EAST
            if not inside:
                raise ValueError(f'Way {way_id} has no node in the selected box')
            count += 1
    if not closed:
        raise ValueError('Missing closing brackets; file may be incomplete')
    if count != expected:
        raise ValueError(f'Expected {expected} ways but found {count}')
    print(f'Validation passed: {count} unique highway ways, with complete node/geometry arrays.')
    print('This structural check does not prove coverage, road access, or route correctness.')

if __name__ == '__main__':
    if len(sys.argv) != 3:
        sys.exit('Usage: python validate_converter_json.py <file> <expected-way-count>')
    try:
        validate(sys.argv[1], int(sys.argv[2]))
    except (OSError, ValueError, json.JSONDecodeError) as exc:
        sys.exit(f'Validation failed: {exc}')
