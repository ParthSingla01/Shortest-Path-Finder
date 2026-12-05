import argparse
import json
import math
from pathlib import Path
import sys
import tempfile

import osmium


def convert(source, output, index, bounds):
    source, output, index = (Path(p) for p in (source, output, index))
    if len({p.resolve() for p in (source, output, index)}) != 3:
        raise ValueError('Source, output and index must be different paths')
    if not source.is_file():
        raise ValueError('Source file not found')
    if output.exists() or index.exists():
        raise ValueError('Output and index must not already exist')
    south, west, north, east = bounds
    if not all(math.isfinite(x) for x in bounds) or not (-90 <= south < north <= 90 and -180 <= west < east <= 180):
        raise ValueError('Invalid bounding box')

    processor = osmium.FileProcessor(str(source)).with_locations(
        f'sparse_file_array,{index}'
    )
    count = 0
    with output.open('x', encoding='utf-8', newline='\n') as dest:
        dest.write('{"elements":[\n')
        for obj in processor:
            if not obj.is_way() or 'highway' not in obj.tags:
                continue
            nodes = []
            geometry = []
            inside = False
            for node in obj.nodes:
                if not node.location.valid():
                    raise ValueError(f'Way {obj.id} references a node without coordinates')
                lat, lon = node.lat, node.lon
                nodes.append(node.ref)
                geometry.append({'lat': lat, 'lon': lon})
                inside |= south <= lat <= north and west <= lon <= east
            if not inside:
                continue
            if count:
                dest.write(',\n')
            json.dump({'type': 'way', 'id': obj.id, 'nodes': nodes,
                       'geometry': geometry, 'tags': dict(obj.tags)},
                      dest, ensure_ascii=False, separators=(',', ':'))
            count += 1
        if count == 0:
            raise ValueError('No highway ways selected')
        dest.write('\n]}\n')
    return count


def self_test():
    fixture = '''<?xml version="1.0" encoding="UTF-8"?>
<osm version="0.6">
  <node id="1" lat="12.97" lon="77.60"/>
  <node id="2" lat="12.98" lon="77.61"/>
  <node id="3" lat="14.00" lon="79.00"/>
  <node id="4" lat="14.01" lon="79.01"/>
  <way id="10"><nd ref="1"/><nd ref="2"/><tag k="highway" v="primary"/><tag k="oneway" v="-1"/><tag k="motorroad" v="yes"/></way>
  <way id="11"><nd ref="2"/><nd ref="3"/><tag k="highway" v="residential"/></way>
  <way id="12"><nd ref="3"/><nd ref="4"/><tag k="highway" v="residential"/></way>
  <way id="13"><nd ref="1"/><nd ref="2"/><tag k="building" v="yes"/></way>
</osm>'''
    with tempfile.TemporaryDirectory(dir='/data') as tmp:
        root = Path(tmp)
        source, output, index = root/'fixture.osm', root/'out.json', root/'index.dat'
        source.write_text(fixture, encoding='utf-8')
        count = convert(source, output, index, (12.8, 77.35, 13.25, 77.85))
        data = json.loads(output.read_text(encoding='utf-8'))
        assert count == 2
        a, b = data['elements']
        assert a == {'type':'way','id':10,'nodes':[1,2],
                     'geometry':[{'lat':12.97,'lon':77.6},{'lat':12.98,'lon':77.61}],
                     'tags':{'highway':'primary','oneway':'-1','motorroad':'yes'}}
        assert b['id'] == 11 and b['nodes'] == [2,3]
        assert b['geometry'][1] == {'lat':14.0,'lon':79.0}
        try:
            convert(source, output, index, (12.8, 77.35, 13.25, 77.85))
        except ValueError:
            pass
        else:
            raise AssertionError('Must refuse to overwrite')
    print('Converter fixture passed.')


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--self-test', action='store_true')
    parser.add_argument('--source')
    parser.add_argument('--output')
    parser.add_argument('--index')
    parser.add_argument('--bbox', nargs=4, type=float, metavar=('SOUTH','WEST','NORTH','EAST'))
    args = parser.parse_args()
    if args.self_test:
        self_test()
        return
    if not all((args.source, args.output, args.index, args.bbox)):
        parser.error('Provide --source, --output, --index and --bbox')
    try:
        count = convert(args.source, args.output, args.index, args.bbox)
        print(f'Selected {count} highway ways.')
    except Exception as exc:
        print(f'Conversion failed: {exc}. Output/index may be incomplete; do not use them.', file=sys.stderr)
        sys.exit(1)


if __name__ == '__main__':
    main()
