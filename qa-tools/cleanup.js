"use strict"
const fs = require("node:fs")
const path = require("node:path")
const { initializeApp, applicationDefault, deleteApp } = require("firebase-admin/app")
const { getFirestore } = require("firebase-admin/firestore")
const { PROJECT, run } = require("./ten")

async function main() {
  const args = process.argv.slice(2)
  const [mode, project, file, confirm] = args
  if (project !== PROJECT || !file || !path.isAbsolute(file) ||
      !((mode === "preview" && args.length === 3) ||
        (mode === "apply" && args.length === 4 && confirm === "XOA-DUNG-10-QA"))) {
    throw new Error("Dùng preview hoặc apply như trong hướng dẫn. Cần đường dẫn tuyệt đối cho bản sao.")
  }
  if (process.env.FIRESTORE_EMULATOR_HOST) throw new Error("CLI thật không chấp nhận biến FIRESTORE_EMULATOR_HOST.")
  const app = initializeApp({projectId:PROJECT,credential:applicationDefault()})
  try {
    const db = getFirestore(app)
    if (mode === "preview") {
      const snapshot = await run(db,PROJECT)
      fs.writeFileSync(file, JSON.stringify(snapshot,null,2)+"\n", {flag:"wx",mode:0o600})
      for (const s of snapshot.docs) {
        console.log(s.path.replace(/(nguoi_dung\/).+(.{5})$/, "$1…$2"))
      }
      console.log("Đã sao lưu 10 tài liệu. Chưa xóa dữ liệu nào.")
      return
    }
    const approved = JSON.parse(fs.readFileSync(file,"utf8"))
    const committed = await run(db,PROJECT,approved)
    console.log("Firestore đã xác nhận giao dịch. Đang đọc lại 10 đường dẫn.")
    const check = await db.getAll(...committed.docs.map(s=>db.doc(s.path)))
    const left = check.filter(s=>s.exists).length
    if (left !== 0) throw new Error("Sau commit còn "+left+" bản. Không chạy lại. Kiểm tra có thao tác ghi khác không.")
    console.log("Đã xóa đúng 10 bản QA. Số bản còn lại tại 10 đường dẫn là 0.")
  } finally { await deleteApp(app) }
}
main().catch(e=>{console.error(e.message);process.exitCode=1})
