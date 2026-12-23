"use strict"
// Test fixture. Only the local Auth and Firestore emulators and a named Android emulator.
const {execFileSync,execFile} = require("node:child_process")
const {promisify} = require("node:util")
const assert = require("node:assert/strict")
const {initializeApp,deleteApp} = require("firebase-admin/app")
const {getAuth} = require("firebase-admin/auth")
const {getFirestore,FieldValue} = require("firebase-admin/firestore")
const {processRequest} = require("./delete-hidden")
const {FIRESTORE_EMULATOR_HOST,FIREBASE_AUTH_EMULATOR_HOST,SPARK_ADB,SPARK_DEVICE} = process.env
assert.equal(FIRESTORE_EMULATOR_HOST,"127.0.0.1:8787")
assert.equal(FIREBASE_AUTH_EMULATOR_HOST,"127.0.0.1:9099")
assert.match(SPARK_DEVICE,/^emulator-\d+$/)
const bridge = ["-s",SPARK_DEVICE]
const sync = (...args)=>execFileSync(SPARK_ADB,[...bridge,...args],{encoding:"utf8",timeout:30000})
async function main(){
  const app = initializeApp({projectId:"demo-cookbook-test"})
  const db = getFirestore(app)
  const ma = "cloud_AndroidDemo123456789"
  const auth = getAuth(app)
  const mapped = []
  let off
  try {
    const user = await auth.createUser({email:"chef@example.com",password:"demo-android-pass"})
    await db.doc("admins/"+user.uid).set({role:"admin"})
    const dish = db.doc("mon_an/"+ma)
    await dish.create({ten:"Món Android",loai:"Món Gỏi",daXoa:true,updatedAt:FieldValue.serverTimestamp()})
    for(const port of ["tcp:8787","tcp:9099"]){
      sync("reverse","--no-rebind",port,port)
      mapped.push(port)
    }
    off = db.collection("yeu_cau_spark").onSnapshot(async snap=>{
      for(const doc of snap.docs) {
        const r=doc.data()
        if(r.result || r.uid!==user.uid || r.ma!==ma || r.action!=="deleteDish") continue
        const before = await processRequest(db,doc.id)
        assert.equal(before.result,"ready")
        const after = await processRequest(db,doc.id,before.snapshot)
        console.log("Android demo request:",after.result)
      }
    })
    const {stdout} = await promisify(execFile)(SPARK_ADB,[...bridge,"shell","am","instrument","-w","-e","spark","demo-only","-e","class","com.example.cookbookai.SparkLocalTest","com.example.cookbookai.test/androidx.test.runner.AndroidJUnitRunner"],{timeout:90000})
    console.log(stdout)
    assert.ok(stdout.includes("OK (1 test)"),"Android instrumentation failed")
    assert.equal((await dish.get()).exists,false)
    assert.ok((await db.doc("mon_da_xoa/"+ma).get()).exists)
  } finally {
    if(off) off()
    for(const port of mapped) sync("reverse","--remove",port)
    await deleteApp(app)
  }
}
main().catch(e=>{console.error(e);process.exitCode=1})
