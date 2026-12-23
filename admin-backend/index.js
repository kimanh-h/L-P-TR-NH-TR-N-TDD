"use strict"
const fs = require("node:fs")
const path = require("node:path")
const {initializeApp,applicationDefault,deleteApp} = require("firebase-admin/app")
const {getFirestore} = require("firebase-admin/firestore")
const {project,processRequest} = require("./delete-hidden")
async function main(args) {
  const [mode,selected,id,file,confirm] = args
  if (selected!==project || !file || !path.isAbsolute(file) || process.env.FIRESTORE_EMULATOR_HOST ||
      !((mode==="preview" && args.length===4) || (mode==="apply" && args.length===5 && confirm==="XAC-NHAN-"+id)))
    throw Error("Xem HUONG_DAN_XOA.md. Cần mã yêu cầu và đường dẫn tuyệt đối tới bản sao.")
  const backup = mode==="apply" ? JSON.parse(fs.readFileSync(file,"utf8")) : undefined
  const app = initializeApp({projectId:project,credential:applicationDefault()})
  try {
    const {result,snapshot} = await processRequest(getFirestore(app),id,backup)
    if (snapshot) {
      fs.writeFileSync(file,JSON.stringify(snapshot,null,2)+"\n",{flag:"wx",mode:0o600})
      console.log(JSON.stringify({action:snapshot.action,path:snapshot.path,name:snapshot.name,newName:snapshot.newName}))
      console.log("Đã sao lưu. Chưa ghi Firestore.")
    } else {
      console.log("Trạng thái yêu cầu:",result)
      if (!["deleted","renamed"].includes(result)) process.exitCode=1
    }
  } finally { await deleteApp(app) }
}
if (require.main===module) main(process.argv.slice(2)).catch(e=>{console.error(e.message);process.exitCode=1})

