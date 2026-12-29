import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, type Doc } from '../api'
import { requestIdFor, settle } from '../requestIds'
import { dateTime } from '../format'
import { useNotify } from '../notify'
import { ErrorNote, Loading } from './Feedback'

interface Upload { file: File; requestId: string }

const content = (file: File) => [file.name, file.size, file.lastModified]

export function Documents({ claimId, closed }: { claimId: number; closed: boolean }) {
  const client = useQueryClient()
  const notify = useNotify()
  const scope = `document:${claimId}`
  const docs = useQuery({ queryKey: ['documents', claimId], queryFn: () => api<Doc[]>(`/claims/${claimId}/documents`) })
  const upload = useMutation({
    mutationFn: ({ file, requestId }: Upload) => {
      const body = new FormData()
      body.append('file', file)
      body.append('requestId', requestId)
      return api<Doc>(`/claims/${claimId}/documents`, { method: 'POST', body })
    },
    onSuccess: (doc, sent) => {
      settle(scope, content(sent.file))
      notify(`${doc.filename} uploaded`)
      client.invalidateQueries({ queryKey: ['documents', claimId] })
      client.invalidateQueries({ queryKey: ['events', claimId] })
    },
  })

  const start = (file: File) => upload.mutate({ file, requestId: requestIdFor(scope, content(file)) })

  return (
    <section className="card">
      {closed ? (
        <p className="muted">This claim is closed, so no more documents can be added.</p>
      ) : (
        <label>
          Attach a PDF, PNG or JPEG (10 MB maximum)
          <input type="file" accept=".pdf,.png,.jpg,.jpeg" disabled={upload.isPending}
            onChange={(e) => {
              const file = e.target.files?.[0]
              if (file) start(file)
              e.target.value = ''
            }} />
        </label>
      )}
      {upload.isPending && <p role="status">Uploading...</p>}
      <ErrorNote error={upload.error}
        onRetry={upload.variables ? () => upload.mutate(upload.variables!) : undefined} />
      {docs.isPending && <Loading />}
      <ErrorNote error={docs.error} onRetry={docs.refetch} />
      {docs.data?.length === 0 && <p className="muted">No documents yet.</p>}
      <ul>
        {docs.data?.map((d) => (
          <li key={d.id}>
            <a href={`/api/v1/documents/${d.id}/content`}>{d.filename}</a>{' '}
            <span className="muted">{Math.ceil(d.sizeBytes / 1024)} KB, {dateTime(d.uploadedAt)}</span>
          </li>
        ))}
      </ul>
    </section>
  )
}
