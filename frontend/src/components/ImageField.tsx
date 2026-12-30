import PhotoCamera from '@mui/icons-material/PhotoCamera'
import { Box, Button, Stack } from '@mui/material'
import { uploadImage } from '../api/client'
import { useAction } from '../hooks'

export function ImageField({ value, onChange, label = 'Add photo' }: { value: string | null; onChange: (url: string | null) => void; label?: string }) {
  const upload = useAction((file: File) => uploadImage(file), [], { onSuccess: onChange })
  return (
    <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
      {value && <Box component="img" src={value} alt="" sx={{ width: 64, height: 64, objectFit: 'cover', borderRadius: 1 }} />}
      <Button component="label" variant="outlined" size="small" startIcon={<PhotoCamera />} loading={upload.isPending}>
        {value ? 'Change photo' : label}
        <input hidden type="file" accept="image/jpeg,image/png,image/webp" onChange={(e) => { const f = e.target.files?.[0]; if (f) upload.mutate(f); e.target.value = '' }} />
      </Button>
      {value && <Button size="small" onClick={() => onChange(null)}>Remove</Button>}
    </Stack>
  )
}
