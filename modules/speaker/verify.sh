src=/odm/etc/usecaseKvManager.xml
stock=ae018c8c01a0fbbe307afc9940b1e64e1e8fb612ea999489eedda77b3800a9db
prior=d2a5d38ad05dca55f6c06d902bc1712698756a457494d66c9e25c651b318882f
patched=8cb0bc1db6cf787df7ff5dd3954656b8a332fa3bfe9a0393e9101e01dfcf8509
cal=/odm/etc/acdbdata/Mi/Mi_acdb_cal.acdb
calhash=b19eb90c767e24dacf4955fbefe20b1be921835ed99a122953af64ccb9e845ef
digest(){ sha256sum "$1" | cut -d ' ' -f1; }
conflict(){
 for id in pocohfp ma131ec21 ma131mix ma131tx ma131rate ma131hfponce; do
   olddir=/data/adb/modules/$id
   if [ -d "$olddir" ] && [ ! -e "$olddir/disable" ] && [ ! -e "$olddir/remove" ]; then return 0; fi
 done
 return 1
}
result=788228d9f04b3a7e5ced0c79b2f70ef84c70cd1898d29cbfa7a3b5c8adcff249
