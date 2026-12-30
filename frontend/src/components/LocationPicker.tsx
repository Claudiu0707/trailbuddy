import type { LatLng } from '../api/types'
import { FitTo, MapView, PickPoint } from './MapView'
import { Polyline } from 'react-leaflet'

export default function LocationPicker({ value, onChange, route }: { value: LatLng | null; onChange: (p: LatLng) => void; route?: LatLng[] }) {
  return (
    <MapView height={260}>
      {route && <><Polyline positions={route} pathOptions={{ color: '#1f6b4a', weight: 4 }} /><FitTo points={route} /></>}
      <PickPoint value={value} onChange={onChange} />
      {value && !route && <FitTo points={[value]} />}
    </MapView>
  )
}
