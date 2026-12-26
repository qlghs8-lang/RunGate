import React, {useEffect, useState} from 'react'
import {createRoot} from 'react-dom/client'
import './style.css'

async function api(path, body) {
  const response = await fetch('/api/v1/' + path, {
    redirect: 'error', credentials: 'omit',
    ...(body && {method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify(body)})
  })
  const data = await response.json().catch(() => null)
  if (!response.ok || !data) throw new Error([response.status, data?.code, data?.message].join(' '))
  return data
}

const stamp = value => new Date(value).toLocaleString('ko-KR',{timeZone:'Asia/Seoul'})
const badge = value => <strong className={value}>{value}</strong>
const observation = obj => obj ? Object.entries(obj).filter(([,v])=>v != null)
  .map(([k,v])=>k+'='+v).join(' · ') : '—'

function Report({detail:d, contract}) {
  const rules = [...contract.common,...contract.operations.flatMap(o=>o.rules)]
  return <>
    {d && <p>검사 #{d.inspectionId} · {d.fixtureId} · {d.contractId} v{d.contractVersion} · 기준 {d.baselineStatus} · 변경 {d.technicalCode?'N/A':d.changedRuleCount+'개'}</p>}
    {d?.technicalCode && <p role="alert">{d.technicalCode} · 모의 실행 보류. {d.technicalCode==='BASELINE_INVALID'?'기준 화면과 계약 버전을 확인하세요.':'Chromium 설치와 로컬 화면 서버를 확인하세요.'}</p>}
    {d?.rules.some(r=>r.codes.includes('AUTH_REQUIRED')) && <p role="alert">인증이 필요한 화면입니다. 인증 상태가 유효한 가상 화면을 선택하세요.</p>}
    <div className="grid">{contract.operations.map(o=>{
      const result=d?.operations.find(x=>x.operationId===o.id)
      return <article key={o.id}><b>{o.label}</b> {badge(result?.status || '검사 대기')}
        <div>{o.id} · 영향 {result?.impact ?? '—'}</div>
        {result?.failedRuleIds.map(id=><div key={id}>{id} · {d.rules.find(r=>r.ruleId===id)?.codes.join(', ')}</div>)}
      </article>
    })}</div>
    {d && <div className="scroll"><table><thead><tr><th>규칙 / 기대 조건 (각 1개)</th><th>판정 / 차이</th><th>기준 관찰</th><th>현재 관찰</th></tr></thead>
      <tbody>{d.rules.map(r=>{
        const e=rules.find(x=>x.id===r.ruleId)
        return <tr key={r.ruleId} className={r.changed?'changed':''}>
          <td><b>{r.ruleId}</b><br/>{contract.version===d.contractVersion && e &&
            [e.label,e.expectedTag,e.expectedType,e.expectedName,e.expectedValue,'표시',e.label?'활성':'',e.requiredEditable?'편집 가능':''].filter(Boolean).join(' · ')}</td>
          <td>{badge(r.state)} {r.changed && '변경'}<br/>{r.codes.join(', ')}</td>
          <td>{observation(r.baselineObservation)}</td><td>{observation(r.currentObservation)}</td>
        </tr>
      })}</tbody></table></div>}
  </>
}

function History({data:{summary:s, inspections, simulations}, open}) {
  return <section>
    <h2>누적 요약</h2>
    <div className="grid">
      <article>전체 검사 <b>{s.inspections}건</b> · 모의 실행 전 검사 포함
        <div>작업 판정　PASS {s.operationPass}　BLOCK {s.operationBlock}　ERROR {s.operationError}</div></article>
      <article>모의 실행 시도 <b>{s.simulationAttempts}건</b> · Mock 호출 {s.mockInvocations}회
        <div>모의 완료 {s.simulated}　차단 {s.blocked}　오류 {s.error}　차단률 {s.simulationAttempts?(100*s.blocked/s.simulationAttempts).toFixed(1)+'%':'—'} (시도 기준)</div></article>
    </div>
    <h2>최근 이력 <small>각 20건 · KST · 번호로 검사 근거 조회</small></h2>
    <div className="grid">
      <div><b>검사</b>{!inspections.length && <p>검사 이력이 없습니다.</p>}
        {inspections.map(i=><p key={i.inspectionId}><button onClick={()=>open(i)}>#{i.inspectionId}</button> {i.fixtureId} · {i.kind} · {stamp(i.startedAt)}
          <br/>{i.operations.map(o=><span key={o.operationId}>{o.operationId} {badge(o.status)} </span>)}</p>)}</div>
      <div><b>모의 실행</b>{!simulations.length && <p>모의 실행 이력이 없습니다.</p>}
        {simulations.map(i=><p key={i.simulationId}><button onClick={()=>open(i)}>#{i.simulationId}</button> {i.fixtureId} · 검사 #{i.inspectionId}
          <br/>{i.operationId} {badge(i.status)} · Mock {i.mockInvocationCount}회</p>)}</div>
    </div>
  </section>
}

function App(){
  const [config,setConfig]=useState()
  const [fixture,setFixture]=useState('')
  const [operation,setOperation]=useState('')
  const [detail,setDetail]=useState()
  const [simulation,setSimulation]=useState()
  const [history,setHistory]=useState()
  const [busy,setBusy]=useState('불러오는 중')
  const [error,setError]=useState('')

  async function refresh(){
    setHistory(null)
    const [summary,inspections,simulations]=await Promise.all(['summary','inspections','simulations'].map(path=>api(path)))
    setHistory({summary,inspections,simulations})
  }
  async function run(label,action){
    setBusy(label+' 중')
    setError('')
    setSimulation(null)
    setDetail(null)
    try { await action() }
    catch(e){ setError(label+' 오류 · '+(e instanceof TypeError?'연결 실패':e.message)+' · 로컬 API와 DB 상태를 확인하고 새로고침해 이력을 확인하세요.') }
    finally { setBusy('') }
  }
  useEffect(()=>{
    run('초기 조회',async()=>{
      const [fixtures,contract]=await Promise.all([api('fixtures'),api('contract')])
      setConfig({fixtures,contract})
      setFixture(fixtures[0].fixtureId)
      setOperation(contract.operations[0].id)
      await refresh()
    })
  },[])

  function submit(simulate){
    run(simulate?'재검사 및 모의 실행':'검사',async()=>{
      setHistory(null)
      try {
        if(simulate){
          const result=await api('simulations',{fixtureId:fixture,operationId:operation,requestId:crypto.randomUUID()})
          setSimulation(result)
          setDetail(await api('inspections/'+result.inspectionId))
        } else setDetail(await api('inspections',{fixtureId:fixture}))
      } finally { await refresh() }
    })
  }
  function open(item){
    run('이력 조회',async()=>{
      const saved=await api('inspections/'+item.inspectionId)
      setFixture(saved.fixtureId)
      setDetail(saved)
      if(item.simulationId) setSimulation(item)
      window.scrollTo(0,0)
    })
  }

  const current=config?.fixtures.find(f=>f.fixtureId===fixture)
  return <>
    <header><h1>RunGate</h1><small>LOCAL PoC　/　가상 화면 전용</small></header>
    <p role="status">{busy || '모의 실행마다 새로 검사합니다. PASS인 선택 작업만 Mock 호출을 기록하며 실제 상품은 변경하지 않습니다.'}</p>
    {error && <p role="alert">{error}</p>}
    {config && <fieldset disabled={!!busy}>
      <section><h2>실행 전 계약 검사</h2>
        <div className="grid">
          <div><label>가상 화면 <select value={fixture} onChange={e=>{
            setFixture(e.target.value)
            setDetail(null)
            setSimulation(null)
            setError('')
          }}>{config.fixtures.map(f=><option key={f.fixtureId} value={f.fixtureId}>{f.label}</option>)}</select></label>
          <button onClick={()=>submit(false)}>검사</button></div>
          <div><label>작업 <select value={operation} onChange={e=>setOperation(e.target.value)}>
            {config.contract.operations.map(o=><option key={o.id} value={o.id}>{o.label}</option>)}</select></label>
          <button onClick={()=>submit(true)}>새 검사 후 모의 실행</button></div>
        </div>
        <p>{fixture} · {current?.description}</p>
        {simulation && <article>모의 실행 #{simulation.simulationId} · {simulation.operationId} {badge(simulation.status)} · Mock {simulation.mockInvocationCount}회</article>}
        <Report detail={detail} contract={config.contract}/>
        <details><summary>기준 및 현재 화면 미리보기 · 읽기 전용</summary>
          <div className="grid">{['baseline',fixture].map((id,i)=><div key={i}>{i?'현재':'기준'} · {id}
            <iframe inert sandbox="" tabIndex={-1} title={i?'현재':'기준'} src={'/demo/fixtures/'+encodeURIComponent(id)}/></div>)}</div>
        </details>
      </section>
      {history && <History data={history} open={open}/>}
    </fieldset>}
  </>
}
createRoot(document.getElementById('root')).render(<App/>)

