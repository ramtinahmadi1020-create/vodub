var __defProp = Object.defineProperty;
var __typeError = (msg) => {
  throw TypeError(msg);
};
var __defNormalProp = (obj, key, value) => key in obj ? __defProp(obj, key, { enumerable: true, configurable: true, writable: true, value }) : obj[key] = value;
var __publicField = (obj, key, value) => __defNormalProp(obj, typeof key !== "symbol" ? key + "" : key, value);
var __accessCheck = (obj, member, msg) => member.has(obj) || __typeError("Cannot " + msg);
var __privateGet = (obj, member, getter) => (__accessCheck(obj, member, "read from private field"), getter ? getter.call(obj) : member.get(obj));
var __privateAdd = (obj, member, value) => member.has(obj) ? __typeError("Cannot add the same private member more than once") : member instanceof WeakSet ? member.add(obj) : member.set(obj, value);
var __privateSet = (obj, member, value, setter) => (__accessCheck(obj, member, "write to private field"), setter ? setter.call(obj, value) : member.set(obj, value), value);

// node_modules/jose/dist/webapi/lib/buffer_utils.js
var encoder = new TextEncoder();
var decoder = new TextDecoder();
var MAX_INT32 = 2 ** 32;
function concat(...buffers) {
  const size = buffers.reduce((acc, { length }) => acc + length, 0);
  const buf = new Uint8Array(size);
  let i = 0;
  for (const buffer of buffers) {
    buf.set(buffer, i);
    i += buffer.length;
  }
  return buf;
}
function encode(string) {
  const bytes = new Uint8Array(string.length);
  for (let i = 0; i < string.length; i++) {
    const code = string.charCodeAt(i);
    if (code > 127) {
      throw new TypeError("non-ASCII string encountered in encode()");
    }
    bytes[i] = code;
  }
  return bytes;
}

// node_modules/jose/dist/webapi/lib/base64.js
function decodeBase64(encoded) {
  const binary = atob(encoded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

// node_modules/jose/dist/webapi/util/base64url.js
function decode(input) {
  let encoded = input;
  if (encoded instanceof Uint8Array) {
    encoded = decoder.decode(encoded);
  }
  encoded = encoded.replace(/-/g, "+").replace(/_/g, "/");
  try {
    return decodeBase64(encoded);
  } catch {
    throw new TypeError("The input to be decoded is not correctly encoded.");
  }
}

// node_modules/jose/dist/webapi/util/errors.js
var JOSEError = class extends Error {
  constructor(message2, options2) {
    super(message2);
    __publicField(this, "code", "ERR_JOSE_GENERIC");
    if (options2 && "cause" in options2) Object.defineProperty(this, "cause", { value: options2.cause, configurable: true, writable: true });
    this.name = this.constructor.name;
  }
};
__publicField(JOSEError, "code", "ERR_JOSE_GENERIC");
var JWTClaimValidationFailed = class extends JOSEError {
  constructor(message2, payload, claim = "unspecified", reason = "unspecified") {
    super(message2);
    __publicField(this, "code", "ERR_JWT_CLAIM_VALIDATION_FAILED");
    __publicField(this, "claim");
    __publicField(this, "reason");
    __publicField(this, "payload");
    Object.defineProperty(this, "cause", { value: { claim, reason, payload }, configurable: true, writable: true });
    this.claim = claim;
    this.reason = reason;
    this.payload = payload;
  }
};
__publicField(JWTClaimValidationFailed, "code", "ERR_JWT_CLAIM_VALIDATION_FAILED");
var JWTExpired = class extends JOSEError {
  constructor(message2, payload, claim = "unspecified", reason = "unspecified") {
    super(message2);
    __publicField(this, "code", "ERR_JWT_EXPIRED");
    __publicField(this, "claim");
    __publicField(this, "reason");
    __publicField(this, "payload");
    Object.defineProperty(this, "cause", { value: { claim, reason, payload }, configurable: true, writable: true });
    this.claim = claim;
    this.reason = reason;
    this.payload = payload;
  }
};
__publicField(JWTExpired, "code", "ERR_JWT_EXPIRED");
var JOSEAlgNotAllowed = class extends JOSEError {
  constructor() {
    super(...arguments);
    __publicField(this, "code", "ERR_JOSE_ALG_NOT_ALLOWED");
  }
};
__publicField(JOSEAlgNotAllowed, "code", "ERR_JOSE_ALG_NOT_ALLOWED");
var JOSENotSupported = class extends JOSEError {
  constructor() {
    super(...arguments);
    __publicField(this, "code", "ERR_JOSE_NOT_SUPPORTED");
  }
};
__publicField(JOSENotSupported, "code", "ERR_JOSE_NOT_SUPPORTED");
var JWSInvalid = class extends JOSEError {
  constructor() {
    super(...arguments);
    __publicField(this, "code", "ERR_JWS_INVALID");
  }
};
__publicField(JWSInvalid, "code", "ERR_JWS_INVALID");
var JWTInvalid = class extends JOSEError {
  constructor() {
    super(...arguments);
    __publicField(this, "code", "ERR_JWT_INVALID");
  }
};
__publicField(JWTInvalid, "code", "ERR_JWT_INVALID");
var JWKSInvalid = class extends JOSEError {
  constructor() {
    super(...arguments);
    __publicField(this, "code", "ERR_JWKS_INVALID");
  }
};
__publicField(JWKSInvalid, "code", "ERR_JWKS_INVALID");
var JWKSNoMatchingKey = class extends JOSEError {
  constructor(message2 = "no applicable key found in the JSON Web Key Set", options2) {
    super(message2, options2);
    __publicField(this, "code", "ERR_JWKS_NO_MATCHING_KEY");
  }
};
__publicField(JWKSNoMatchingKey, "code", "ERR_JWKS_NO_MATCHING_KEY");
var _a, _b;
var JWKSMultipleMatchingKeys = class extends (_b = JOSEError, _a = Symbol.asyncIterator, _b) {
  constructor(message2 = "multiple matching keys found in the JSON Web Key Set", options2) {
    super(message2, options2);
    __publicField(this, _a);
    __publicField(this, "code", "ERR_JWKS_MULTIPLE_MATCHING_KEYS");
  }
};
__publicField(JWKSMultipleMatchingKeys, "code", "ERR_JWKS_MULTIPLE_MATCHING_KEYS");
var JWKSTimeout = class extends JOSEError {
  constructor(message2 = "request timed out", options2) {
    super(message2, options2);
    __publicField(this, "code", "ERR_JWKS_TIMEOUT");
  }
};
__publicField(JWKSTimeout, "code", "ERR_JWKS_TIMEOUT");
var JWSSignatureVerificationFailed = class extends JOSEError {
  constructor(message2 = "signature verification failed", options2) {
    super(message2, options2);
    __publicField(this, "code", "ERR_JWS_SIGNATURE_VERIFICATION_FAILED");
  }
};
__publicField(JWSSignatureVerificationFailed, "code", "ERR_JWS_SIGNATURE_VERIFICATION_FAILED");

// node_modules/jose/dist/webapi/lib/crypto_key.js
var unusable = (name, prop = "algorithm.name") => new TypeError(`CryptoKey does not support this operation, its ${prop} must be ${name}`);
var isAlgorithm = (algorithm, name) => algorithm.name === name;
function getHashLength(hash2) {
  return parseInt(hash2.name.slice(4), 10);
}
function getNamedCurve(alg) {
  switch (alg) {
    case "ES256":
      return "P-256";
    case "ES384":
      return "P-384";
    case "ES512":
      return "P-521";
    default:
      throw new Error("unreachable");
  }
}
function checkUsage(key, usage) {
  if (usage && !key.usages.includes(usage)) {
    throw new TypeError(`CryptoKey does not support this operation, its usages must include ${usage}.`);
  }
}
function checkSigCryptoKey(key, alg, usage) {
  switch (alg) {
    case "HS256":
    case "HS384":
    case "HS512": {
      if (!isAlgorithm(key.algorithm, "HMAC"))
        throw unusable("HMAC");
      const expected = parseInt(alg.slice(2), 10);
      const actual = getHashLength(key.algorithm.hash);
      if (actual !== expected)
        throw unusable(`SHA-${expected}`, "algorithm.hash");
      break;
    }
    case "RS256":
    case "RS384":
    case "RS512": {
      if (!isAlgorithm(key.algorithm, "RSASSA-PKCS1-v1_5"))
        throw unusable("RSASSA-PKCS1-v1_5");
      const expected = parseInt(alg.slice(2), 10);
      const actual = getHashLength(key.algorithm.hash);
      if (actual !== expected)
        throw unusable(`SHA-${expected}`, "algorithm.hash");
      break;
    }
    case "PS256":
    case "PS384":
    case "PS512": {
      if (!isAlgorithm(key.algorithm, "RSA-PSS"))
        throw unusable("RSA-PSS");
      const expected = parseInt(alg.slice(2), 10);
      const actual = getHashLength(key.algorithm.hash);
      if (actual !== expected)
        throw unusable(`SHA-${expected}`, "algorithm.hash");
      break;
    }
    case "Ed25519":
    case "EdDSA": {
      if (!isAlgorithm(key.algorithm, "Ed25519"))
        throw unusable("Ed25519");
      break;
    }
    case "ML-DSA-44":
    case "ML-DSA-65":
    case "ML-DSA-87": {
      if (!isAlgorithm(key.algorithm, alg))
        throw unusable(alg);
      break;
    }
    case "ES256":
    case "ES384":
    case "ES512": {
      if (!isAlgorithm(key.algorithm, "ECDSA"))
        throw unusable("ECDSA");
      const expected = getNamedCurve(alg);
      const actual = key.algorithm.namedCurve;
      if (actual !== expected)
        throw unusable(expected, "algorithm.namedCurve");
      break;
    }
    default:
      throw new TypeError("CryptoKey does not support this operation");
  }
  checkUsage(key, usage);
}

// node_modules/jose/dist/webapi/lib/invalid_key_input.js
function message(msg, actual, ...types) {
  var _a3;
  types = types.filter(Boolean);
  if (types.length > 2) {
    const last = types.pop();
    msg += `one of type ${types.join(", ")}, or ${last}.`;
  } else if (types.length === 2) {
    msg += `one of type ${types[0]} or ${types[1]}.`;
  } else {
    msg += `of type ${types[0]}.`;
  }
  if (actual == null) {
    msg += ` Received ${actual}`;
  } else if (typeof actual === "function" && actual.name) {
    msg += ` Received function ${actual.name}`;
  } else if (typeof actual === "object" && actual != null) {
    if ((_a3 = actual.constructor) == null ? void 0 : _a3.name) {
      msg += ` Received an instance of ${actual.constructor.name}`;
    }
  }
  return msg;
}
var invalidKeyInput = (actual, ...types) => message("Key must be ", actual, ...types);
var withAlg = (alg, actual, ...types) => message(`Key for the ${alg} algorithm must be `, actual, ...types);

// node_modules/jose/dist/webapi/lib/is_key_like.js
var isCryptoKey = (key) => {
  if ((key == null ? void 0 : key[Symbol.toStringTag]) === "CryptoKey")
    return true;
  try {
    return key instanceof CryptoKey;
  } catch {
    return false;
  }
};
var isKeyObject = (key) => (key == null ? void 0 : key[Symbol.toStringTag]) === "KeyObject";
var isKeyLike = (key) => isCryptoKey(key) || isKeyObject(key);

// node_modules/jose/dist/webapi/lib/is_disjoint.js
function isDisjoint(...headers) {
  const sources = headers.filter(Boolean);
  if (sources.length === 0 || sources.length === 1) {
    return true;
  }
  let acc;
  for (const header of sources) {
    const parameters = Object.keys(header);
    if (!acc || acc.size === 0) {
      acc = new Set(parameters);
      continue;
    }
    for (const parameter of parameters) {
      if (acc.has(parameter)) {
        return false;
      }
      acc.add(parameter);
    }
  }
  return true;
}

// node_modules/jose/dist/webapi/lib/is_object.js
var isObjectLike = (value) => typeof value === "object" && value !== null;
function isObject(input) {
  if (!isObjectLike(input) || Object.prototype.toString.call(input) !== "[object Object]") {
    return false;
  }
  if (Object.getPrototypeOf(input) === null) {
    return true;
  }
  let proto = input;
  while (Object.getPrototypeOf(proto) !== null) {
    proto = Object.getPrototypeOf(proto);
  }
  return Object.getPrototypeOf(input) === proto;
}

// node_modules/jose/dist/webapi/lib/check_key_length.js
function checkKeyLength(alg, key) {
  if (alg.startsWith("RS") || alg.startsWith("PS")) {
    const { modulusLength } = key.algorithm;
    if (typeof modulusLength !== "number" || modulusLength < 2048) {
      throw new TypeError(`${alg} requires key modulusLength to be 2048 bits or larger`);
    }
  }
}

// node_modules/jose/dist/webapi/lib/jwk_to_key.js
function subtleMapping(jwk) {
  let algorithm;
  let keyUsages;
  switch (jwk.kty) {
    case "AKP": {
      switch (jwk.alg) {
        case "ML-DSA-44":
        case "ML-DSA-65":
        case "ML-DSA-87":
          algorithm = { name: jwk.alg };
          keyUsages = jwk.priv ? ["sign"] : ["verify"];
          break;
        default:
          throw new JOSENotSupported('Invalid or unsupported JWK "alg" (Algorithm) Parameter value');
      }
      break;
    }
    case "RSA": {
      switch (jwk.alg) {
        case "PS256":
        case "PS384":
        case "PS512":
          algorithm = { name: "RSA-PSS", hash: `SHA-${jwk.alg.slice(-3)}` };
          keyUsages = jwk.d ? ["sign"] : ["verify"];
          break;
        case "RS256":
        case "RS384":
        case "RS512":
          algorithm = { name: "RSASSA-PKCS1-v1_5", hash: `SHA-${jwk.alg.slice(-3)}` };
          keyUsages = jwk.d ? ["sign"] : ["verify"];
          break;
        case "RSA-OAEP":
        case "RSA-OAEP-256":
        case "RSA-OAEP-384":
        case "RSA-OAEP-512":
          algorithm = {
            name: "RSA-OAEP",
            hash: `SHA-${parseInt(jwk.alg.slice(-3), 10) || 1}`
          };
          keyUsages = jwk.d ? ["decrypt", "unwrapKey"] : ["encrypt", "wrapKey"];
          break;
        default:
          throw new JOSENotSupported('Invalid or unsupported JWK "alg" (Algorithm) Parameter value');
      }
      break;
    }
    case "EC": {
      switch (jwk.alg) {
        case "ES256":
          algorithm = { name: "ECDSA", namedCurve: "P-256" };
          keyUsages = jwk.d ? ["sign"] : ["verify"];
          break;
        case "ES384":
          algorithm = { name: "ECDSA", namedCurve: "P-384" };
          keyUsages = jwk.d ? ["sign"] : ["verify"];
          break;
        case "ES512":
          algorithm = { name: "ECDSA", namedCurve: "P-521" };
          keyUsages = jwk.d ? ["sign"] : ["verify"];
          break;
        case "ECDH-ES":
        case "ECDH-ES+A128KW":
        case "ECDH-ES+A192KW":
        case "ECDH-ES+A256KW":
          algorithm = { name: "ECDH", namedCurve: jwk.crv };
          keyUsages = jwk.d ? ["deriveBits"] : [];
          break;
        default:
          throw new JOSENotSupported('Invalid or unsupported JWK "alg" (Algorithm) Parameter value');
      }
      break;
    }
    case "OKP": {
      switch (jwk.alg) {
        case "Ed25519":
        case "EdDSA":
          algorithm = { name: "Ed25519" };
          keyUsages = jwk.d ? ["sign"] : ["verify"];
          break;
        case "ECDH-ES":
        case "ECDH-ES+A128KW":
        case "ECDH-ES+A192KW":
        case "ECDH-ES+A256KW":
          algorithm = { name: jwk.crv };
          keyUsages = jwk.d ? ["deriveBits"] : [];
          break;
        default:
          throw new JOSENotSupported('Invalid or unsupported JWK "alg" (Algorithm) Parameter value');
      }
      break;
    }
    default:
      throw new JOSENotSupported('Invalid or unsupported JWK "kty" (Key Type) Parameter value');
  }
  return { algorithm, keyUsages };
}
async function jwkToKey(jwk) {
  var _a3, _b3;
  if (!jwk.alg) {
    throw new TypeError('"alg" argument is required when "jwk.alg" is not present');
  }
  const { algorithm, keyUsages } = subtleMapping(jwk);
  const keyData = { ...jwk };
  if (keyData.kty !== "AKP") {
    delete keyData.alg;
  }
  delete keyData.use;
  return crypto.subtle.importKey("jwk", keyData, algorithm, (_a3 = jwk.ext) != null ? _a3 : jwk.d || jwk.priv ? false : true, (_b3 = jwk.key_ops) != null ? _b3 : keyUsages);
}

// node_modules/jose/dist/webapi/key/import.js
async function importJWK(jwk, alg, options2) {
  var _a3;
  if (!isObject(jwk)) {
    throw new TypeError("JWK must be an object");
  }
  let ext;
  alg != null ? alg : alg = jwk.alg;
  ext != null ? ext : ext = (_a3 = options2 == null ? void 0 : options2.extractable) != null ? _a3 : jwk.ext;
  switch (jwk.kty) {
    case "oct":
      if (typeof jwk.k !== "string" || !jwk.k) {
        throw new TypeError('missing "k" (Key Value) Parameter value');
      }
      return decode(jwk.k);
    case "RSA":
      if ("oth" in jwk && jwk.oth !== void 0) {
        throw new JOSENotSupported('RSA JWK "oth" (Other Primes Info) Parameter value is not supported');
      }
      return jwkToKey({ ...jwk, alg, ext });
    case "AKP": {
      if (typeof jwk.alg !== "string" || !jwk.alg) {
        throw new TypeError('missing "alg" (Algorithm) Parameter value');
      }
      if (alg !== void 0 && alg !== jwk.alg) {
        throw new TypeError("JWK alg and alg option value mismatch");
      }
      return jwkToKey({ ...jwk, ext });
    }
    case "EC":
    case "OKP":
      return jwkToKey({ ...jwk, alg, ext });
    default:
      throw new JOSENotSupported('Unsupported "kty" (Key Type) Parameter value');
  }
}

// node_modules/jose/dist/webapi/lib/validate_crit.js
function validateCrit(Err, recognizedDefault, recognizedOption, protectedHeader, joseHeader) {
  if (joseHeader.crit !== void 0 && (protectedHeader == null ? void 0 : protectedHeader.crit) === void 0) {
    throw new Err('"crit" (Critical) Header Parameter MUST be integrity protected');
  }
  if (!protectedHeader || protectedHeader.crit === void 0) {
    return /* @__PURE__ */ new Set();
  }
  if (!Array.isArray(protectedHeader.crit) || protectedHeader.crit.length === 0 || protectedHeader.crit.some((input) => typeof input !== "string" || input.length === 0)) {
    throw new Err('"crit" (Critical) Header Parameter MUST be an array of non-empty strings when present');
  }
  let recognized;
  if (recognizedOption !== void 0) {
    recognized = new Map([...Object.entries(recognizedOption), ...recognizedDefault.entries()]);
  } else {
    recognized = recognizedDefault;
  }
  for (const parameter of protectedHeader.crit) {
    if (!recognized.has(parameter)) {
      throw new JOSENotSupported(`Extension Header Parameter "${parameter}" is not recognized`);
    }
    if (joseHeader[parameter] === void 0) {
      throw new Err(`Extension Header Parameter "${parameter}" is missing`);
    }
    if (recognized.get(parameter) && protectedHeader[parameter] === void 0) {
      throw new Err(`Extension Header Parameter "${parameter}" MUST be integrity protected`);
    }
  }
  return new Set(protectedHeader.crit);
}

// node_modules/jose/dist/webapi/lib/validate_algorithms.js
function validateAlgorithms(option, algorithms) {
  if (algorithms !== void 0 && (!Array.isArray(algorithms) || algorithms.some((s) => typeof s !== "string"))) {
    throw new TypeError(`"${option}" option must be an array of strings`);
  }
  if (!algorithms) {
    return void 0;
  }
  return new Set(algorithms);
}

// node_modules/jose/dist/webapi/lib/is_jwk.js
var isJWK = (key) => isObject(key) && typeof key.kty === "string";
var isPrivateJWK = (key) => key.kty !== "oct" && (key.kty === "AKP" && typeof key.priv === "string" || typeof key.d === "string");
var isPublicJWK = (key) => key.kty !== "oct" && key.d === void 0 && key.priv === void 0;
var isSecretJWK = (key) => key.kty === "oct" && typeof key.k === "string";

// node_modules/jose/dist/webapi/lib/normalize_key.js
var cache;
var handleJWK = async (key, jwk, alg, freeze = false) => {
  cache || (cache = /* @__PURE__ */ new WeakMap());
  let cached = cache.get(key);
  if (cached == null ? void 0 : cached[alg]) {
    return cached[alg];
  }
  const cryptoKey = await jwkToKey({ ...jwk, alg });
  if (freeze)
    Object.freeze(key);
  if (!cached) {
    cache.set(key, { [alg]: cryptoKey });
  } else {
    cached[alg] = cryptoKey;
  }
  return cryptoKey;
};
var handleKeyObject = (keyObject, alg) => {
  var _a3;
  cache || (cache = /* @__PURE__ */ new WeakMap());
  let cached = cache.get(keyObject);
  if (cached == null ? void 0 : cached[alg]) {
    return cached[alg];
  }
  const isPublic = keyObject.type === "public";
  const extractable = isPublic ? true : false;
  let cryptoKey;
  if (keyObject.asymmetricKeyType === "x25519") {
    switch (alg) {
      case "ECDH-ES":
      case "ECDH-ES+A128KW":
      case "ECDH-ES+A192KW":
      case "ECDH-ES+A256KW":
        break;
      default:
        throw new TypeError("given KeyObject instance cannot be used for this algorithm");
    }
    cryptoKey = keyObject.toCryptoKey(keyObject.asymmetricKeyType, extractable, isPublic ? [] : ["deriveBits"]);
  }
  if (keyObject.asymmetricKeyType === "ed25519") {
    if (alg !== "EdDSA" && alg !== "Ed25519") {
      throw new TypeError("given KeyObject instance cannot be used for this algorithm");
    }
    cryptoKey = keyObject.toCryptoKey(keyObject.asymmetricKeyType, extractable, [
      isPublic ? "verify" : "sign"
    ]);
  }
  switch (keyObject.asymmetricKeyType) {
    case "ml-dsa-44":
    case "ml-dsa-65":
    case "ml-dsa-87": {
      if (alg !== keyObject.asymmetricKeyType.toUpperCase()) {
        throw new TypeError("given KeyObject instance cannot be used for this algorithm");
      }
      cryptoKey = keyObject.toCryptoKey(keyObject.asymmetricKeyType, extractable, [
        isPublic ? "verify" : "sign"
      ]);
    }
  }
  if (keyObject.asymmetricKeyType === "rsa") {
    let hash2;
    switch (alg) {
      case "RSA-OAEP":
        hash2 = "SHA-1";
        break;
      case "RS256":
      case "PS256":
      case "RSA-OAEP-256":
        hash2 = "SHA-256";
        break;
      case "RS384":
      case "PS384":
      case "RSA-OAEP-384":
        hash2 = "SHA-384";
        break;
      case "RS512":
      case "PS512":
      case "RSA-OAEP-512":
        hash2 = "SHA-512";
        break;
      default:
        throw new TypeError("given KeyObject instance cannot be used for this algorithm");
    }
    if (alg.startsWith("RSA-OAEP")) {
      return keyObject.toCryptoKey({
        name: "RSA-OAEP",
        hash: hash2
      }, extractable, isPublic ? ["encrypt"] : ["decrypt"]);
    }
    cryptoKey = keyObject.toCryptoKey({
      name: alg.startsWith("PS") ? "RSA-PSS" : "RSASSA-PKCS1-v1_5",
      hash: hash2
    }, extractable, [isPublic ? "verify" : "sign"]);
  }
  if (keyObject.asymmetricKeyType === "ec") {
    const nist = /* @__PURE__ */ new Map([
      ["prime256v1", "P-256"],
      ["secp384r1", "P-384"],
      ["secp521r1", "P-521"]
    ]);
    const namedCurve = nist.get((_a3 = keyObject.asymmetricKeyDetails) == null ? void 0 : _a3.namedCurve);
    if (!namedCurve) {
      throw new TypeError("given KeyObject instance cannot be used for this algorithm");
    }
    if (alg === "ES256" && namedCurve === "P-256") {
      cryptoKey = keyObject.toCryptoKey({
        name: "ECDSA",
        namedCurve
      }, extractable, [isPublic ? "verify" : "sign"]);
    }
    if (alg === "ES384" && namedCurve === "P-384") {
      cryptoKey = keyObject.toCryptoKey({
        name: "ECDSA",
        namedCurve
      }, extractable, [isPublic ? "verify" : "sign"]);
    }
    if (alg === "ES512" && namedCurve === "P-521") {
      cryptoKey = keyObject.toCryptoKey({
        name: "ECDSA",
        namedCurve
      }, extractable, [isPublic ? "verify" : "sign"]);
    }
    if (alg.startsWith("ECDH-ES")) {
      cryptoKey = keyObject.toCryptoKey({
        name: "ECDH",
        namedCurve
      }, extractable, isPublic ? [] : ["deriveBits"]);
    }
  }
  if (!cryptoKey) {
    throw new TypeError("given KeyObject instance cannot be used for this algorithm");
  }
  if (!cached) {
    cache.set(keyObject, { [alg]: cryptoKey });
  } else {
    cached[alg] = cryptoKey;
  }
  return cryptoKey;
};
async function normalizeKey(key, alg) {
  if (key instanceof Uint8Array) {
    return key;
  }
  if (isCryptoKey(key)) {
    return key;
  }
  if (isKeyObject(key)) {
    if (key.type === "secret") {
      return key.export();
    }
    if ("toCryptoKey" in key && typeof key.toCryptoKey === "function") {
      try {
        return handleKeyObject(key, alg);
      } catch (err) {
        if (err instanceof TypeError) {
          throw err;
        }
      }
    }
    let jwk = key.export({ format: "jwk" });
    return handleJWK(key, jwk, alg);
  }
  if (isJWK(key)) {
    if (key.k) {
      return decode(key.k);
    }
    return handleJWK(key, key, alg, true);
  }
  throw new Error("unreachable");
}

// node_modules/jose/dist/webapi/lib/check_key_type.js
var tag = (key) => key == null ? void 0 : key[Symbol.toStringTag];
var jwkMatchesOp = (alg, key, usage) => {
  var _a3, _b3;
  if (key.use !== void 0) {
    let expected;
    switch (usage) {
      case "sign":
      case "verify":
        expected = "sig";
        break;
      case "encrypt":
      case "decrypt":
        expected = "enc";
        break;
    }
    if (key.use !== expected) {
      throw new TypeError(`Invalid key for this operation, its "use" must be "${expected}" when present`);
    }
  }
  if (key.alg !== void 0 && key.alg !== alg) {
    throw new TypeError(`Invalid key for this operation, its "alg" must be "${alg}" when present`);
  }
  if (Array.isArray(key.key_ops)) {
    let expectedKeyOp;
    switch (true) {
      case (usage === "sign" || usage === "verify"):
      case alg === "dir":
      case alg.includes("CBC-HS"):
        expectedKeyOp = usage;
        break;
      case alg.startsWith("PBES2"):
        expectedKeyOp = "deriveBits";
        break;
      case /^A\d{3}(?:GCM)?(?:KW)?$/.test(alg):
        if (!alg.includes("GCM") && alg.endsWith("KW")) {
          expectedKeyOp = usage === "encrypt" ? "wrapKey" : "unwrapKey";
        } else {
          expectedKeyOp = usage;
        }
        break;
      case (usage === "encrypt" && alg.startsWith("RSA")):
        expectedKeyOp = "wrapKey";
        break;
      case usage === "decrypt":
        expectedKeyOp = alg.startsWith("RSA") ? "unwrapKey" : "deriveBits";
        break;
    }
    if (expectedKeyOp && ((_b3 = (_a3 = key.key_ops) == null ? void 0 : _a3.includes) == null ? void 0 : _b3.call(_a3, expectedKeyOp)) === false) {
      throw new TypeError(`Invalid key for this operation, its "key_ops" must include "${expectedKeyOp}" when present`);
    }
  }
  return true;
};
var symmetricTypeCheck = (alg, key, usage) => {
  if (key instanceof Uint8Array)
    return;
  if (isJWK(key)) {
    if (isSecretJWK(key) && jwkMatchesOp(alg, key, usage))
      return;
    throw new TypeError(`JSON Web Key for symmetric algorithms must have JWK "kty" (Key Type) equal to "oct" and the JWK "k" (Key Value) present`);
  }
  if (!isKeyLike(key)) {
    throw new TypeError(withAlg(alg, key, "CryptoKey", "KeyObject", "JSON Web Key", "Uint8Array"));
  }
  if (key.type !== "secret") {
    throw new TypeError(`${tag(key)} instances for symmetric algorithms must be of type "secret"`);
  }
};
var asymmetricTypeCheck = (alg, key, usage) => {
  if (isJWK(key)) {
    switch (usage) {
      case "decrypt":
      case "sign":
        if (isPrivateJWK(key) && jwkMatchesOp(alg, key, usage))
          return;
        throw new TypeError(`JSON Web Key for this operation must be a private JWK`);
      case "encrypt":
      case "verify":
        if (isPublicJWK(key) && jwkMatchesOp(alg, key, usage))
          return;
        throw new TypeError(`JSON Web Key for this operation must be a public JWK`);
    }
  }
  if (!isKeyLike(key)) {
    throw new TypeError(withAlg(alg, key, "CryptoKey", "KeyObject", "JSON Web Key"));
  }
  if (key.type === "secret") {
    throw new TypeError(`${tag(key)} instances for asymmetric algorithms must not be of type "secret"`);
  }
  if (key.type === "public") {
    switch (usage) {
      case "sign":
        throw new TypeError(`${tag(key)} instances for asymmetric algorithm signing must be of type "private"`);
      case "decrypt":
        throw new TypeError(`${tag(key)} instances for asymmetric algorithm decryption must be of type "private"`);
    }
  }
  if (key.type === "private") {
    switch (usage) {
      case "verify":
        throw new TypeError(`${tag(key)} instances for asymmetric algorithm verifying must be of type "public"`);
      case "encrypt":
        throw new TypeError(`${tag(key)} instances for asymmetric algorithm encryption must be of type "public"`);
    }
  }
};
function checkKeyType(alg, key, usage) {
  switch (alg.substring(0, 2)) {
    case "A1":
    case "A2":
    case "di":
    case "HS":
    case "PB":
      symmetricTypeCheck(alg, key, usage);
      break;
    default:
      asymmetricTypeCheck(alg, key, usage);
  }
}

// node_modules/jose/dist/webapi/lib/subtle_dsa.js
function subtleAlgorithm(alg, algorithm) {
  const hash2 = `SHA-${alg.slice(-3)}`;
  switch (alg) {
    case "HS256":
    case "HS384":
    case "HS512":
      return { hash: hash2, name: "HMAC" };
    case "PS256":
    case "PS384":
    case "PS512":
      return { hash: hash2, name: "RSA-PSS", saltLength: parseInt(alg.slice(-3), 10) >> 3 };
    case "RS256":
    case "RS384":
    case "RS512":
      return { hash: hash2, name: "RSASSA-PKCS1-v1_5" };
    case "ES256":
    case "ES384":
    case "ES512":
      return { hash: hash2, name: "ECDSA", namedCurve: algorithm.namedCurve };
    case "Ed25519":
    case "EdDSA":
      return { name: "Ed25519" };
    case "ML-DSA-44":
    case "ML-DSA-65":
    case "ML-DSA-87":
      return { name: alg };
    default:
      throw new JOSENotSupported(`alg ${alg} is not supported either by JOSE or your javascript runtime`);
  }
}

// node_modules/jose/dist/webapi/lib/get_sign_verify_key.js
async function getSigKey(alg, key, usage) {
  if (key instanceof Uint8Array) {
    if (!alg.startsWith("HS")) {
      throw new TypeError(invalidKeyInput(key, "CryptoKey", "KeyObject", "JSON Web Key"));
    }
    return crypto.subtle.importKey("raw", key, { hash: `SHA-${alg.slice(-3)}`, name: "HMAC" }, false, [usage]);
  }
  checkSigCryptoKey(key, alg, usage);
  return key;
}

// node_modules/jose/dist/webapi/lib/verify.js
async function verify(alg, key, signature, data) {
  const cryptoKey = await getSigKey(alg, key, "verify");
  checkKeyLength(alg, cryptoKey);
  const algorithm = subtleAlgorithm(alg, cryptoKey.algorithm);
  try {
    return await crypto.subtle.verify(algorithm, cryptoKey, signature, data);
  } catch {
    return false;
  }
}

// node_modules/jose/dist/webapi/jws/flattened/verify.js
async function flattenedVerify(jws, key, options2) {
  if (!isObject(jws)) {
    throw new JWSInvalid("Flattened JWS must be an object");
  }
  if (jws.protected === void 0 && jws.header === void 0) {
    throw new JWSInvalid('Flattened JWS must have either of the "protected" or "header" members');
  }
  if (jws.protected !== void 0 && typeof jws.protected !== "string") {
    throw new JWSInvalid("JWS Protected Header incorrect type");
  }
  if (jws.payload === void 0) {
    throw new JWSInvalid("JWS Payload missing");
  }
  if (typeof jws.signature !== "string") {
    throw new JWSInvalid("JWS Signature missing or incorrect type");
  }
  if (jws.header !== void 0 && !isObject(jws.header)) {
    throw new JWSInvalid("JWS Unprotected Header incorrect type");
  }
  let parsedProt = {};
  if (jws.protected) {
    try {
      const protectedHeader = decode(jws.protected);
      parsedProt = JSON.parse(decoder.decode(protectedHeader));
    } catch {
      throw new JWSInvalid("JWS Protected Header is invalid");
    }
  }
  if (!isDisjoint(parsedProt, jws.header)) {
    throw new JWSInvalid("JWS Protected and JWS Unprotected Header Parameter names must be disjoint");
  }
  const joseHeader = {
    ...parsedProt,
    ...jws.header
  };
  const extensions = validateCrit(JWSInvalid, /* @__PURE__ */ new Map([["b64", true]]), options2 == null ? void 0 : options2.crit, parsedProt, joseHeader);
  let b64 = true;
  if (extensions.has("b64")) {
    b64 = parsedProt.b64;
    if (typeof b64 !== "boolean") {
      throw new JWSInvalid('The "b64" (base64url-encode payload) Header Parameter must be a boolean');
    }
  }
  const { alg } = joseHeader;
  if (typeof alg !== "string" || !alg) {
    throw new JWSInvalid('JWS "alg" (Algorithm) Header Parameter missing or invalid');
  }
  const algorithms = options2 && validateAlgorithms("algorithms", options2.algorithms);
  if (algorithms && !algorithms.has(alg)) {
    throw new JOSEAlgNotAllowed('"alg" (Algorithm) Header Parameter value not allowed');
  }
  if (b64) {
    if (typeof jws.payload !== "string") {
      throw new JWSInvalid("JWS Payload must be a string");
    }
  } else if (typeof jws.payload !== "string" && !(jws.payload instanceof Uint8Array)) {
    throw new JWSInvalid("JWS Payload must be a string or an Uint8Array instance");
  }
  let resolvedKey = false;
  if (typeof key === "function") {
    key = await key(parsedProt, jws);
    resolvedKey = true;
  }
  checkKeyType(alg, key, "verify");
  const data = concat(jws.protected !== void 0 ? encode(jws.protected) : new Uint8Array(), encode("."), typeof jws.payload === "string" ? b64 ? encode(jws.payload) : encoder.encode(jws.payload) : jws.payload);
  let signature;
  try {
    signature = decode(jws.signature);
  } catch {
    throw new JWSInvalid("Failed to base64url decode the signature");
  }
  const k = await normalizeKey(key, alg);
  const verified = await verify(alg, k, signature, data);
  if (!verified) {
    throw new JWSSignatureVerificationFailed();
  }
  let payload;
  if (b64) {
    try {
      payload = decode(jws.payload);
    } catch {
      throw new JWSInvalid("Failed to base64url decode the payload");
    }
  } else if (typeof jws.payload === "string") {
    payload = encoder.encode(jws.payload);
  } else {
    payload = jws.payload;
  }
  const result = { payload };
  if (jws.protected !== void 0) {
    result.protectedHeader = parsedProt;
  }
  if (jws.header !== void 0) {
    result.unprotectedHeader = jws.header;
  }
  if (resolvedKey) {
    return { ...result, key: k };
  }
  return result;
}

// node_modules/jose/dist/webapi/jws/compact/verify.js
async function compactVerify(jws, key, options2) {
  if (jws instanceof Uint8Array) {
    jws = decoder.decode(jws);
  }
  if (typeof jws !== "string") {
    throw new JWSInvalid("Compact JWS must be a string or Uint8Array");
  }
  const { 0: protectedHeader, 1: payload, 2: signature, length } = jws.split(".");
  if (length !== 3) {
    throw new JWSInvalid("Invalid Compact JWS");
  }
  const verified = await flattenedVerify({ payload, protected: protectedHeader, signature }, key, options2);
  const result = { payload: verified.payload, protectedHeader: verified.protectedHeader };
  if (typeof key === "function") {
    return { ...result, key: verified.key };
  }
  return result;
}

// node_modules/jose/dist/webapi/lib/jwt_claims_set.js
var epoch = (date) => Math.floor(date.getTime() / 1e3);
var minute = 60;
var hour = minute * 60;
var day = hour * 24;
var week = day * 7;
var year = day * 365.25;
var REGEX = /^(\+|\-)? ?(\d+|\d+\.\d+) ?(seconds?|secs?|s|minutes?|mins?|m|hours?|hrs?|h|days?|d|weeks?|w|years?|yrs?|y)(?: (ago|from now))?$/i;
function secs(str) {
  const matched = REGEX.exec(str);
  if (!matched || matched[4] && matched[1]) {
    throw new TypeError("Invalid time period format");
  }
  const value = parseFloat(matched[2]);
  const unit = matched[3].toLowerCase();
  let numericDate;
  switch (unit) {
    case "sec":
    case "secs":
    case "second":
    case "seconds":
    case "s":
      numericDate = Math.round(value);
      break;
    case "minute":
    case "minutes":
    case "min":
    case "mins":
    case "m":
      numericDate = Math.round(value * minute);
      break;
    case "hour":
    case "hours":
    case "hr":
    case "hrs":
    case "h":
      numericDate = Math.round(value * hour);
      break;
    case "day":
    case "days":
    case "d":
      numericDate = Math.round(value * day);
      break;
    case "week":
    case "weeks":
    case "w":
      numericDate = Math.round(value * week);
      break;
    default:
      numericDate = Math.round(value * year);
      break;
  }
  if (matched[1] === "-" || matched[4] === "ago") {
    return -numericDate;
  }
  return numericDate;
}
var normalizeTyp = (value) => {
  if (value.includes("/")) {
    return value.toLowerCase();
  }
  return `application/${value.toLowerCase()}`;
};
var checkAudiencePresence = (audPayload, audOption) => {
  if (typeof audPayload === "string") {
    return audOption.includes(audPayload);
  }
  if (Array.isArray(audPayload)) {
    return audOption.some(Set.prototype.has.bind(new Set(audPayload)));
  }
  return false;
};
function validateClaimsSet(protectedHeader, encodedPayload, options2 = {}) {
  let payload;
  try {
    payload = JSON.parse(decoder.decode(encodedPayload));
  } catch {
  }
  if (!isObject(payload)) {
    throw new JWTInvalid("JWT Claims Set must be a top-level JSON object");
  }
  const { typ } = options2;
  if (typ && (typeof protectedHeader.typ !== "string" || normalizeTyp(protectedHeader.typ) !== normalizeTyp(typ))) {
    throw new JWTClaimValidationFailed('unexpected "typ" JWT header value', payload, "typ", "check_failed");
  }
  const { requiredClaims = [], issuer, subject, audience, maxTokenAge } = options2;
  const presenceCheck = [...requiredClaims];
  if (maxTokenAge !== void 0)
    presenceCheck.push("iat");
  if (audience !== void 0)
    presenceCheck.push("aud");
  if (subject !== void 0)
    presenceCheck.push("sub");
  if (issuer !== void 0)
    presenceCheck.push("iss");
  for (const claim of new Set(presenceCheck.reverse())) {
    if (!(claim in payload)) {
      throw new JWTClaimValidationFailed(`missing required "${claim}" claim`, payload, claim, "missing");
    }
  }
  if (issuer && !(Array.isArray(issuer) ? issuer : [issuer]).includes(payload.iss)) {
    throw new JWTClaimValidationFailed('unexpected "iss" claim value', payload, "iss", "check_failed");
  }
  if (subject && payload.sub !== subject) {
    throw new JWTClaimValidationFailed('unexpected "sub" claim value', payload, "sub", "check_failed");
  }
  if (audience && !checkAudiencePresence(payload.aud, typeof audience === "string" ? [audience] : audience)) {
    throw new JWTClaimValidationFailed('unexpected "aud" claim value', payload, "aud", "check_failed");
  }
  let tolerance;
  switch (typeof options2.clockTolerance) {
    case "string":
      tolerance = secs(options2.clockTolerance);
      break;
    case "number":
      tolerance = options2.clockTolerance;
      break;
    case "undefined":
      tolerance = 0;
      break;
    default:
      throw new TypeError("Invalid clockTolerance option type");
  }
  const { currentDate } = options2;
  const now = epoch(currentDate || /* @__PURE__ */ new Date());
  if ((payload.iat !== void 0 || maxTokenAge) && typeof payload.iat !== "number") {
    throw new JWTClaimValidationFailed('"iat" claim must be a number', payload, "iat", "invalid");
  }
  if (payload.nbf !== void 0) {
    if (typeof payload.nbf !== "number") {
      throw new JWTClaimValidationFailed('"nbf" claim must be a number', payload, "nbf", "invalid");
    }
    if (payload.nbf > now + tolerance) {
      throw new JWTClaimValidationFailed('"nbf" claim timestamp check failed', payload, "nbf", "check_failed");
    }
  }
  if (payload.exp !== void 0) {
    if (typeof payload.exp !== "number") {
      throw new JWTClaimValidationFailed('"exp" claim must be a number', payload, "exp", "invalid");
    }
    if (payload.exp <= now - tolerance) {
      throw new JWTExpired('"exp" claim timestamp check failed', payload, "exp", "check_failed");
    }
  }
  if (maxTokenAge) {
    const age = now - payload.iat;
    const max = typeof maxTokenAge === "number" ? maxTokenAge : secs(maxTokenAge);
    if (age - tolerance > max) {
      throw new JWTExpired('"iat" claim timestamp check failed (too far in the past)', payload, "iat", "check_failed");
    }
    if (age < 0 - tolerance) {
      throw new JWTClaimValidationFailed('"iat" claim timestamp check failed (it should be in the past)', payload, "iat", "check_failed");
    }
  }
  return payload;
}

// node_modules/jose/dist/webapi/jwt/verify.js
async function jwtVerify(jwt, key, options2) {
  var _a3;
  const verified = await compactVerify(jwt, key, options2);
  if (((_a3 = verified.protectedHeader.crit) == null ? void 0 : _a3.includes("b64")) && verified.protectedHeader.b64 === false) {
    throw new JWTInvalid("JWTs MUST NOT use unencoded payload");
  }
  const payload = validateClaimsSet(verified.protectedHeader, verified.payload, options2);
  const result = { payload, protectedHeader: verified.protectedHeader };
  if (typeof key === "function") {
    return { ...result, key: verified.key };
  }
  return result;
}

// node_modules/jose/dist/webapi/jwks/local.js
function getKtyFromAlg(alg) {
  switch (typeof alg === "string" && alg.slice(0, 2)) {
    case "RS":
    case "PS":
      return "RSA";
    case "ES":
      return "EC";
    case "Ed":
      return "OKP";
    case "ML":
      return "AKP";
    default:
      throw new JOSENotSupported('Unsupported "alg" value for a JSON Web Key Set');
  }
}
function isJWKSLike(jwks) {
  return jwks && typeof jwks === "object" && Array.isArray(jwks.keys) && jwks.keys.every(isJWKLike);
}
function isJWKLike(key) {
  return isObject(key);
}
var _jwks, _cached;
var LocalJWKSet = class {
  constructor(jwks) {
    __privateAdd(this, _jwks);
    __privateAdd(this, _cached, /* @__PURE__ */ new WeakMap());
    if (!isJWKSLike(jwks)) {
      throw new JWKSInvalid("JSON Web Key Set malformed");
    }
    __privateSet(this, _jwks, structuredClone(jwks));
  }
  jwks() {
    return __privateGet(this, _jwks);
  }
  async getKey(protectedHeader, token) {
    const { alg, kid } = { ...protectedHeader, ...token == null ? void 0 : token.header };
    const kty = getKtyFromAlg(alg);
    const candidates = __privateGet(this, _jwks).keys.filter((jwk2) => {
      let candidate = kty === jwk2.kty;
      if (candidate && typeof kid === "string") {
        candidate = kid === jwk2.kid;
      }
      if (candidate && (typeof jwk2.alg === "string" || kty === "AKP")) {
        candidate = alg === jwk2.alg;
      }
      if (candidate && typeof jwk2.use === "string") {
        candidate = jwk2.use === "sig";
      }
      if (candidate && Array.isArray(jwk2.key_ops)) {
        candidate = jwk2.key_ops.includes("verify");
      }
      if (candidate) {
        switch (alg) {
          case "ES256":
            candidate = jwk2.crv === "P-256";
            break;
          case "ES384":
            candidate = jwk2.crv === "P-384";
            break;
          case "ES512":
            candidate = jwk2.crv === "P-521";
            break;
          case "Ed25519":
          case "EdDSA":
            candidate = jwk2.crv === "Ed25519";
            break;
        }
      }
      return candidate;
    });
    const { 0: jwk, length } = candidates;
    if (length === 0) {
      throw new JWKSNoMatchingKey();
    }
    if (length !== 1) {
      const error = new JWKSMultipleMatchingKeys();
      const _cached2 = __privateGet(this, _cached);
      error[Symbol.asyncIterator] = async function* () {
        for (const jwk2 of candidates) {
          try {
            yield await importWithAlgCache(_cached2, jwk2, alg);
          } catch {
          }
        }
      };
      throw error;
    }
    return importWithAlgCache(__privateGet(this, _cached), jwk, alg);
  }
};
_jwks = new WeakMap();
_cached = new WeakMap();
async function importWithAlgCache(cache2, jwk, alg) {
  const cached = cache2.get(jwk) || cache2.set(jwk, {}).get(jwk);
  if (cached[alg] === void 0) {
    const key = await importJWK({ ...jwk, ext: true }, alg);
    if (key instanceof Uint8Array || key.type !== "public") {
      throw new JWKSInvalid("JSON Web Key Set members must be public keys");
    }
    cached[alg] = key;
  }
  return cached[alg];
}
function createLocalJWKSet(jwks) {
  const set = new LocalJWKSet(jwks);
  const localJWKSet = async (protectedHeader, token) => set.getKey(protectedHeader, token);
  Object.defineProperties(localJWKSet, {
    jwks: {
      value: () => structuredClone(set.jwks()),
      enumerable: false,
      configurable: false,
      writable: false
    }
  });
  return localJWKSet;
}

// node_modules/jose/dist/webapi/jwks/remote.js
function isCloudflareWorkers() {
  return true;
}
var USER_AGENT;
var _a2, _b2;
if (typeof navigator === "undefined" || !((_b2 = (_a2 = navigator.userAgent) == null ? void 0 : _a2.startsWith) == null ? void 0 : _b2.call(_a2, "Mozilla/5.0 "))) {
  const NAME = "jose";
  const VERSION = "v6.1.3";
  USER_AGENT = `${NAME}/${VERSION}`;
}
var customFetch = Symbol();
async function fetchJwks(url, headers, signal, fetchImpl = fetch) {
  const response2 = await fetchImpl(url, {
    method: "GET",
    signal,
    redirect: "manual",
    headers
  }).catch((err) => {
    if (err.name === "TimeoutError") {
      throw new JWKSTimeout();
    }
    throw err;
  });
  if (response2.status !== 200) {
    throw new JOSEError("Expected 200 OK from the JSON Web Key Set HTTP response");
  }
  try {
    return await response2.json();
  } catch {
    throw new JOSEError("Failed to parse the JSON Web Key Set HTTP response as JSON");
  }
}
var jwksCache = Symbol();
function isFreshJwksCache(input, cacheMaxAge) {
  if (typeof input !== "object" || input === null) {
    return false;
  }
  if (!("uat" in input) || typeof input.uat !== "number" || Date.now() - input.uat >= cacheMaxAge) {
    return false;
  }
  if (!("jwks" in input) || !isObject(input.jwks) || !Array.isArray(input.jwks.keys) || !Array.prototype.every.call(input.jwks.keys, isObject)) {
    return false;
  }
  return true;
}
var _url, _timeoutDuration, _cooldownDuration, _cacheMaxAge, _jwksTimestamp, _pendingFetch, _headers, _customFetch, _local, _cache;
var RemoteJWKSet = class {
  constructor(url, options2) {
    __privateAdd(this, _url);
    __privateAdd(this, _timeoutDuration);
    __privateAdd(this, _cooldownDuration);
    __privateAdd(this, _cacheMaxAge);
    __privateAdd(this, _jwksTimestamp);
    __privateAdd(this, _pendingFetch);
    __privateAdd(this, _headers);
    __privateAdd(this, _customFetch);
    __privateAdd(this, _local);
    __privateAdd(this, _cache);
    if (!(url instanceof URL)) {
      throw new TypeError("url must be an instance of URL");
    }
    __privateSet(this, _url, new URL(url.href));
    __privateSet(this, _timeoutDuration, typeof (options2 == null ? void 0 : options2.timeoutDuration) === "number" ? options2 == null ? void 0 : options2.timeoutDuration : 5e3);
    __privateSet(this, _cooldownDuration, typeof (options2 == null ? void 0 : options2.cooldownDuration) === "number" ? options2 == null ? void 0 : options2.cooldownDuration : 3e4);
    __privateSet(this, _cacheMaxAge, typeof (options2 == null ? void 0 : options2.cacheMaxAge) === "number" ? options2 == null ? void 0 : options2.cacheMaxAge : 6e5);
    __privateSet(this, _headers, new Headers(options2 == null ? void 0 : options2.headers));
    if (USER_AGENT && !__privateGet(this, _headers).has("User-Agent")) {
      __privateGet(this, _headers).set("User-Agent", USER_AGENT);
    }
    if (!__privateGet(this, _headers).has("accept")) {
      __privateGet(this, _headers).set("accept", "application/json");
      __privateGet(this, _headers).append("accept", "application/jwk-set+json");
    }
    __privateSet(this, _customFetch, options2 == null ? void 0 : options2[customFetch]);
    if ((options2 == null ? void 0 : options2[jwksCache]) !== void 0) {
      __privateSet(this, _cache, options2 == null ? void 0 : options2[jwksCache]);
      if (isFreshJwksCache(options2 == null ? void 0 : options2[jwksCache], __privateGet(this, _cacheMaxAge))) {
        __privateSet(this, _jwksTimestamp, __privateGet(this, _cache).uat);
        __privateSet(this, _local, createLocalJWKSet(__privateGet(this, _cache).jwks));
      }
    }
  }
  pendingFetch() {
    return !!__privateGet(this, _pendingFetch);
  }
  coolingDown() {
    return typeof __privateGet(this, _jwksTimestamp) === "number" ? Date.now() < __privateGet(this, _jwksTimestamp) + __privateGet(this, _cooldownDuration) : false;
  }
  fresh() {
    return typeof __privateGet(this, _jwksTimestamp) === "number" ? Date.now() < __privateGet(this, _jwksTimestamp) + __privateGet(this, _cacheMaxAge) : false;
  }
  jwks() {
    var _a3;
    return (_a3 = __privateGet(this, _local)) == null ? void 0 : _a3.jwks();
  }
  async getKey(protectedHeader, token) {
    if (!__privateGet(this, _local) || !this.fresh()) {
      await this.reload();
    }
    try {
      return await __privateGet(this, _local).call(this, protectedHeader, token);
    } catch (err) {
      if (err instanceof JWKSNoMatchingKey) {
        if (this.coolingDown() === false) {
          await this.reload();
          return __privateGet(this, _local).call(this, protectedHeader, token);
        }
      }
      throw err;
    }
  }
  async reload() {
    if (__privateGet(this, _pendingFetch) && isCloudflareWorkers()) {
      __privateSet(this, _pendingFetch, void 0);
    }
    __privateGet(this, _pendingFetch) || __privateSet(this, _pendingFetch, fetchJwks(__privateGet(this, _url).href, __privateGet(this, _headers), AbortSignal.timeout(__privateGet(this, _timeoutDuration)), __privateGet(this, _customFetch)).then((json) => {
      __privateSet(this, _local, createLocalJWKSet(json));
      if (__privateGet(this, _cache)) {
        __privateGet(this, _cache).uat = Date.now();
        __privateGet(this, _cache).jwks = json;
      }
      __privateSet(this, _jwksTimestamp, Date.now());
      __privateSet(this, _pendingFetch, void 0);
    }).catch((err) => {
      __privateSet(this, _pendingFetch, void 0);
      throw err;
    }));
    await __privateGet(this, _pendingFetch);
  }
};
_url = new WeakMap();
_timeoutDuration = new WeakMap();
_cooldownDuration = new WeakMap();
_cacheMaxAge = new WeakMap();
_jwksTimestamp = new WeakMap();
_pendingFetch = new WeakMap();
_headers = new WeakMap();
_customFetch = new WeakMap();
_local = new WeakMap();
_cache = new WeakMap();
function createRemoteJWKSet(url, options2) {
  const set = new RemoteJWKSet(url, options2);
  const remoteJWKSet = async (protectedHeader, token) => set.getKey(protectedHeader, token);
  Object.defineProperties(remoteJWKSet, {
    coolingDown: {
      get: () => set.coolingDown(),
      enumerable: true,
      configurable: false
    },
    fresh: {
      get: () => set.fresh(),
      enumerable: true,
      configurable: false
    },
    reload: {
      value: () => set.reload(),
      enumerable: true,
      configurable: false,
      writable: false
    },
    reloading: {
      get: () => set.pendingFetch(),
      enumerable: true,
      configurable: false
    },
    jwks: {
      value: () => set.jwks(),
      enumerable: true,
      configurable: false,
      writable: false
    }
  });
  return remoteJWKSet;
}

// catalog-admin.mjs
var tables = { film: "films", series: "series", episode: "episodes" };
var labels = { film: "\u0641\u06CC\u0644\u0645", series: "\u0633\u0631\u06CC\u0627\u0644", episode: "\u0642\u0633\u0645\u062A" };
var integer = (s) => typeof s === "string" && /^[1-9]\d*$/.test(s) && Number.isSafeInteger(+s);
var entryType = (kind) => Object.hasOwn(tables, kind);
async function catalogAdmin(request, url, db, ctx) {
  var _a3, _b3, _c, _d;
  const { html, response: response2, escape: escape2, fields, genres: genres2, secureUrl: secureUrl2 } = ctx;
  const path = url.pathname;
  const home = '<p><a href="/">\u067E\u0646\u0644 \u0627\u0635\u0644\u06CC</a> \xB7 <a href="/admin/catalog">\u0645\u062F\u06CC\u0631\u06CC\u062A \u0641\u06CC\u0644\u0645 \u0648 \u0633\u0631\u06CC\u0627\u0644</a></p>';
  const page = (body) => html(home + body);
  const action = (verb2, kind2, id2) => `/admin/catalog/${verb2}?kind=${kind2}&amp;id=${id2}`;
  const links = (kind2, id2) => `<a href="${action("edit", kind2, id2)}">\u0648\u06CC\u0631\u0627\u06CC\u0634</a> \xB7 <a href="${action("delete", kind2, id2)}">\u062D\u0630\u0641</a>`;
  if (request.method === "GET" && path === "/admin/catalog") {
    const view = url.searchParams.get("view") || "film";
    if (view !== "film" && view !== "series" && view !== "episode") return response2("Invalid view", 400);
    const q = (url.searchParams.get("q") || "").trim().slice(0, 120);
    const after = url.searchParams.get("after") || "0";
    const parent = url.searchParams.get("series") || "";
    if (after !== "0" && !integer(after) || parent && !integer(parent)) return response2("Invalid page", 400);
    const rows = view === "film" ? await db.prepare("SELECT id,title FROM films WHERE id>? AND instr(lower(title),lower(?))>0 ORDER BY id LIMIT 26").bind(+after, q).all() : view === "series" ? await db.prepare("SELECT id,name FROM series WHERE id>? AND instr(lower(name),lower(?))>0 ORDER BY id LIMIT 26").bind(+after, q).all() : await db.prepare(`SELECT e.id,e.title,e.episode,s.name FROM episodes e JOIN series s ON s.id=e.series_id
          WHERE e.id>? AND (?=0 OR e.series_id=?) AND (instr(lower(e.title),lower(?))>0 OR instr(lower(s.name),lower(?))>0 OR cast(e.episode as text)=?) ORDER BY e.id LIMIT 26`).bind(+after, +parent, +parent, q, q, q).all();
    const entries = rows.results.slice(0, 25);
    const next = entries.length === 25 && rows.results.length > 25 ? `<p><a href="/admin/catalog?view=${view}&amp;series=${parent}&amp;q=${encodeURIComponent(q)}&amp;after=${entries[24].id}">\u0635\u0641\u062D\u0647\u0654 \u0628\u0639\u062F</a></p>` : "";
    return page(`<h2>\u0645\u062F\u06CC\u0631\u06CC\u062A \u06A9\u0627\u062A\u0627\u0644\u0648\u06AF: ${labels[view]}</h2><p><a href="/admin/catalog?view=film">\u0641\u06CC\u0644\u0645\u200C\u0647\u0627</a> \xB7 <a href="/admin/catalog?view=series">\u0633\u0631\u06CC\u0627\u0644\u200C\u0647\u0627</a> \xB7 <a href="/admin/catalog?view=episode">\u0647\u0645\u0647\u0654 \u0642\u0633\u0645\u062A\u200C\u0647\u0627</a></p>
      <form method=get action=/admin/catalog><input type=hidden name=view value="${view}"><input type=hidden name=series value="${parent}"><input name=q maxlength=120 placeholder="\u062C\u0633\u062A\u200C\u0648\u062C\u0648" value="${escape2(q)}"><button>\u062C\u0633\u062A\u200C\u0648\u062C\u0648</button></form>
      ${entries.length ? entries.map((row2) => {
      var _a4;
      return `<section><strong>${escape2((_a4 = row2.title) != null ? _a4 : row2.name)}</strong>${view === "episode" ? ` \xB7 ${escape2(row2.name)} \xB7 \u0642\u0633\u0645\u062A ${row2.episode}` : ""}<p>${links(view, row2.id)}${view === "series" ? ` \xB7 <a href="/admin/catalog?view=episode&amp;series=${row2.id}">\u062F\u06CC\u062F\u0646 \u0642\u0633\u0645\u062A\u200C\u0647\u0627</a>` : ""}</p></section>`;
    }).join("") : "<p>\u0646\u062A\u06CC\u062C\u0647\u200C\u0627\u06CC \u067E\u06CC\u062F\u0627 \u0646\u0634\u062F.</p>"}${next}`);
  }
  const verb = path.slice("/admin/catalog/".length);
  if (verb !== "edit" && verb !== "delete") return response2("Not found", 404);
  const kind = url.searchParams.get("kind"), id = url.searchParams.get("id");
  if (!entryType(kind) || !integer(id)) return response2("Invalid item", 400);
  const table = tables[kind];
  const row = await db.prepare(`SELECT * FROM ${table} WHERE id=?`).bind(+id).first();
  if (!row) return response2("Not found", 404);
  if (request.method === "GET") {
    if (verb === "delete") return page(`<form method=post action="${action(verb, kind, id)}"><h2>\u062D\u0630\u0641 ${labels[kind]}: ${escape2((_a3 = row.title) != null ? _a3 : row.name)}</h2><p>${kind === "series" ? "\u0628\u0627 \u062D\u0630\u0641 \u0633\u0631\u06CC\u0627\u0644\u060C \u0647\u0645\u0647\u0654 \u0642\u0633\u0645\u062A\u200C\u0647\u0627\u06CC \u0622\u0646 \u0647\u0645 \u062D\u0630\u0641 \u0645\u06CC\u200C\u0634\u0648\u0646\u062F." : "\u0627\u06CC\u0646 \u0645\u0648\u0631\u062F \u0627\u0632 \u06A9\u0627\u062A\u0627\u0644\u0648\u06AF \u062D\u0630\u0641 \u0645\u06CC\u200C\u0634\u0648\u062F."}</p><button name=confirm value=yes>\u062A\u0623\u06CC\u06CC\u062F \u062D\u0630\u0641</button></form>`);
    const editor = kind === "series" ? `<label>\u0646\u0627\u0645 \u0633\u0631\u06CC\u0627\u0644 <input name=name required maxlength=160 value="${escape2(row.name)}"></label>` : `
      ${kind === "episode" ? `<label>\u0634\u0645\u0627\u0631\u0647\u0654 \u0642\u0633\u0645\u062A <input name=episode type=number min=1 max=100000 required value="${row.episode}"></label>` : ""}
      <label>\u0639\u0646\u0648\u0627\u0646 <input name=title required maxlength=160 value="${escape2(row.title)}"></label>
      <label>\u0698\u0627\u0646\u0631 <select name=genre>${genres2.map((v) => `<option${v === row.genre ? " selected" : ""}>${escape2(v)}</option>`).join("")}</select></label>
      <label>\u062E\u0644\u0627\u0635\u0647 <textarea name=summary required maxlength=2000>${escape2(row.summary)}</textarea></label>
      <label>\u0644\u06CC\u0646\u06A9 \u06A9\u0627\u0648\u0631 <input name=cover type=url required value="${escape2(row.cover)}"></label>
      <label>\u0644\u06CC\u0646\u06A9 \u067E\u062E\u0634 <input name=media type=url required value="${escape2(row.media)}"></label>`;
    return page(`<form method=post action="${action(verb, kind, id)}"><h2>\u0648\u06CC\u0631\u0627\u06CC\u0634 ${labels[kind]}</h2>${editor}<button>\u0630\u062E\u06CC\u0631\u0647</button></form>`);
  }
  if (request.method !== "POST") return response2("Method not allowed", 405);
  const data = await fields();
  if (!data) return response2("Invalid form", 400);
  const back = () => response2(null, 303, { Location: `/admin/catalog?view=${kind}${kind === "episode" ? `&series=${row.series_id}` : ""}` });
  if (verb === "delete") {
    if (data.get("confirm") !== "yes") return response2("Confirmation required", 400);
    if (kind === "series") await db.batch([db.prepare("DELETE FROM episodes WHERE series_id=?").bind(+id), db.prepare("DELETE FROM series WHERE id=?").bind(+id)]);
    else await db.prepare(`DELETE FROM ${table} WHERE id=?`).bind(+id).run();
    return back();
  }
  let result;
  if (kind === "series") {
    const name = (_b3 = data.get("name")) == null ? void 0 : _b3.trim();
    if (!name || name.length > 160) return response2("Invalid series name", 400);
    result = await db.prepare("UPDATE OR IGNORE series SET name=? WHERE id=?").bind(name, +id).run();
  } else {
    const title = (_c = data.get("title")) == null ? void 0 : _c.trim(), summary = (_d = data.get("summary")) == null ? void 0 : _d.trim(), genre = data.get("genre"), cover = data.get("cover"), media = data.get("media");
    if (!title || title.length > 160 || !summary || summary.length > 2e3 || !genres2.includes(genre) || !secureUrl2(cover) || !secureUrl2(media)) return response2("Invalid content", 400);
    if (kind === "episode") {
      const episode = data.get("episode");
      if (!integer(episode) || +episode > 1e5) return response2("Invalid episode", 400);
      result = await db.prepare("UPDATE OR IGNORE episodes SET title=?,genre=?,summary=?,cover=?,media=?,episode=? WHERE id=?").bind(title, genre, summary, cover, media, +episode, +id).run();
    } else result = await db.prepare("UPDATE films SET title=?,genre=?,summary=?,cover=?,media=? WHERE id=?").bind(title, genre, summary, cover, media, +id).run();
  }
  return result.meta.changes ? back() : response2("Item no longer exists or conflicts with another item", 409);
}

// control.mjs
var products = ["vodub_pass_1m", "vodub_pass_3m", "vodub_pass_6m", "vodub_pass_12m"];
var genres = ["Action", "Adventure", "Animation", "Comedy", "Crime", "Documentary", "Drama", "Family", "Fantasy", "History", "Horror", "Music", "Mystery", "Romance", "Science Fiction", "Sport", "Thriller", "War", "Western"];
var escape = (value) => String(value).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);
var options = (values) => values.map((v) => `<option>${escape(v)}</option>`).join("");
var numeric = (value, min, max) => /^\d+$/.test(value != null ? value : "") && +value >= min && +value <= max;
var validCode = (code) => typeof code === "string" && /^[A-Z0-9_-]{6,40}$/.test(code);
var secureUrl = (value) => {
  try {
    const u = new URL(value);
    return u.protocol === "https:" && !u.username && !u.password && value.length <= 2048;
  } catch {
    return false;
  }
};
var constantMatch = (a, b) => {
  let diff = 0;
  for (let i = 0; i < 64; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
};
async function control(request, env, url, { hash: hash2, random: random2, cookie: cookie2, getCookie: getCookie2, response: response2 }, automation = false) {
  var _a3, _b3, _c, _d, _e, _f, _g, _h, _i, _j, _k, _l, _m, _n, _o, _p, _q;
  const path = url.pathname, method = request.method;
  const now = Math.floor(Date.now() / 1e3);
  const Db = env.DB;
  const json = (body, status = 200) => response2(JSON.stringify(body), status, { "Content-Type": "application/json; charset=utf-8" });
  const policy = () => Db.prepare("SELECT min_build, label FROM release_policy WHERE id=1").first();
  const html = (body) => response2(`<!doctype html><html lang="fa" dir="rtl"><meta charset=utf-8><meta name=viewport content="width=device-width"><title>\u0645\u062F\u06CC\u0631\u06CC\u062A VoDub</title><style>body{font:17px system-ui;background:#17191d;color:#eee;max-width:52rem;margin:auto;padding:1rem}section,form{background:#242830;padding:1rem;margin:1rem 0;border-radius:1rem}input,select,textarea,button{padding:.6rem;margin:.25rem;max-width:95%} a{color:#aef}</style><h1>\u0645\u062F\u06CC\u0631\u06CC\u062A VoDub</h1>${body}</html>`, 200, { "Content-Type": "text/html; charset=utf-8", "Referrer-Policy": "same-origin", "Content-Security-Policy": "default-src 'none'; style-src 'unsafe-inline'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'" });
  async function fields() {
    var _a4, _b4;
    if (!((_a4 = request.headers.get("Content-Type")) == null ? void 0 : _a4.startsWith("application/x-www-form-urlencoded"))) return null;
    const reader = (_b4 = request.body) == null ? void 0 : _b4.getReader();
    if (!reader) return null;
    let size = 0, body = "";
    const decoder2 = new TextDecoder();
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      size += value.length;
      if (size > 8192) {
        await reader.cancel();
        return null;
      }
      body += decoder2.decode(value, { stream: true });
    }
    return new URLSearchParams(body + decoder2.decode());
  }
  if (path === "/api/automation") {
    const routes = { list: "/admin/catalog", add: "/admin/film", edit: "/admin/catalog/edit", delete: "/admin/catalog/delete", update: "/admin/update", gift: "/admin/coupon", delete_gift: "/admin/coupon/delete" };
    if (method === "GET") return json({
      version: 1,
      endpoint: "/api/automation",
      method: "POST",
      content_type: "application/x-www-form-urlencoded",
      auth: "Authorization: Bearer <scope token>; keep in the automation platform secret vault",
      actions: {
        list: { query: "kind=film|series|episode, after=0; returns at most 25 items and next cursor" },
        add: { kind: "film or episode", fields: "title, genre, summary, cover, media; episode also needs episode, series (numeric id or new), series_name if new" },
        edit: { query: "kind=film|series|episode&id=ID", fields: "film/episode: title, genre, summary, cover, media, episode if applicable; series: name" },
        delete: { query: "kind=film|series|episode&id=ID", fields: "confirm=yes; deletes all episodes when kind=series" },
        update: { fields: "build (exact Android versionCode; 0 disables enforcement)" },
        gift: { fields: "code, sku, uses, hours" },
        delete_gift: { fields: "key (SHA-256 of uppercase code)" }
      },
      genres,
      products,
      usage: "Use ?action=ACTION. Separate catalog, deletion, update and gift credentials. Do not retry a write blindly after an ambiguous response."
    });
    if (method !== "POST") return json({ error: "method_not_allowed" }, 405);
    const action = url.searchParams.get("action");
    if (!Object.hasOwn(routes, action)) return json({ error: "invalid_action" }, 400);
    const secret = action === "update" ? env.AUTOMATION_UPDATE_TOKEN : action === "gift" || action === "delete_gift" ? env.AUTOMATION_GIFT_TOKEN : action === "delete" ? env.AUTOMATION_DELETE_TOKEN : env.AUTOMATION_CATALOG_TOKEN;
    const token2 = (_a3 = /^Bearer ([a-f0-9]{64})$/.exec(request.headers.get("Authorization") || "")) == null ? void 0 : _a3[1];
    if (!token2 || !/^[a-f0-9]{64}$/.test(secret || "") || !constantMatch(await hash2(token2), await hash2(secret))) return json({ error: "unauthorized" }, 401);
    if (action === "list") {
      const kind = url.searchParams.get("kind") || "film", after = url.searchParams.get("after") || "0";
      const tables2 = { film: "films", series: "series", episode: "episodes" };
      if (!Object.hasOwn(tables2, kind) || !numeric(after, 0, Number.MAX_SAFE_INTEGER)) return json({ error: "invalid_filter" }, 400);
      const { results } = await Db.prepare(`SELECT * FROM ${tables2[kind]} WHERE id>? ORDER BY id LIMIT 26`).bind(+after).all();
      return json({ items: results.slice(0, 25), next: results.length > 25 ? results[24].id : null });
    }
    const target = new URL(routes[action], url.origin);
    for (const name of ["kind", "id"]) if (url.searchParams.has(name)) target.searchParams.set(name, url.searchParams.get(name));
    const result = await control(request, env, target, { hash: hash2, random: random2, cookie: cookie2, getCookie: getCookie2, response: response2 }, true);
    return result.status === 303 ? json({ ok: true }) : json({ error: await result.text() }, result.status);
  }
  if (method === "GET" && path === "/api/update") return json({ ...await policy() || { min_build: 0, label: "" }, exact: true });
  if (path === "/api/films" || path === "/api/coupons/check" || path === "/api/coupons/redeem" || path === "/api/entitlement" || path === "/api/profile") {
    const current2 = await policy(), build = request.headers.get("X-VoDub-Build");
    if ((current2 == null ? void 0 : current2.min_build) > 0 && (!numeric(build, 1, 2147483647) || +build !== current2.min_build)) return json({ error: "update_required", ...current2 }, 426);
    const bearer = /^Bearer ([a-f0-9]{64})$/.exec(request.headers.get("Authorization") || "");
    const account = bearer && await Db.prepare("SELECT google_sub FROM sessions WHERE session_hash=? AND expires>?").bind(await hash2(bearer[1]), now).first();
    if (!account) return json({ error: "unauthorized" }, 401);
    const entitlement = () => Db.prepare("SELECT expires FROM entitlements WHERE google_sub=?").bind(account.google_sub).first();
    if (path === "/api/profile" && method === "GET") {
      const { results } = await Db.prepare("SELECT sku FROM voice_entitlements WHERE google_sub=? ORDER BY sku LIMIT 100").bind(account.google_sub).all();
      return json({ expires: (_c = (_b3 = await entitlement()) == null ? void 0 : _b3.expires) != null ? _c : 0, server_time: now, voices: results.map((row) => row.sku) });
    }
    if (path === "/api/entitlement" && method === "GET") return json({ expires: (_e = (_d = await entitlement()) == null ? void 0 : _d.expires) != null ? _e : 0, server_time: now });
    if (path === "/api/coupons/redeem" && method === "POST") {
      const form = await fields(), code = (_f = form == null ? void 0 : form.get("code")) == null ? void 0 : _f.trim().toUpperCase();
      if (!validCode(code)) return json({ error: "invalid_code" }, 400);
      const claim = await Db.prepare(`INSERT INTO coupon_claims (code_hash,google_sub,sku,claimed)
        SELECT code_hash,?,sku,? FROM coupons WHERE code_hash=? AND expires>? AND used<max_uses AND percent=100
        AND sku IN ('vodub_pass_1m','vodub_pass_3m','vodub_pass_6m','vodub_pass_12m')
        ON CONFLICT(code_hash,google_sub) DO NOTHING RETURNING sku`).bind(account.google_sub, now, await hash2(code), now).first();
      return claim ? json({ sku: claim.sku, expires: (_g = await entitlement()) == null ? void 0 : _g.expires, server_time: now }) : json({ error: "unavailable_code" }, 404);
    }
    if (path === "/api/films" && method === "GET") {
      const after = (_h = url.searchParams.get("after")) != null ? _h : "0", genre = (_i = url.searchParams.get("genre")) != null ? _i : "", q = ((_j = url.searchParams.get("q")) != null ? _j : "").trim();
      if (!numeric(after, 0, Number.MAX_SAFE_INTEGER) || q.length > 100 || genre && !genres.includes(genre)) return json({ error: "invalid_filter" }, 400);
      const series2 = url.searchParams.get("series");
      if (series2 !== null) {
        if (!numeric(series2, 1, Number.MAX_SAFE_INTEGER)) return json({ error: "invalid_series" }, 400);
        const { results: results2 } = await Db.prepare(`SELECT e.episode AS id,e.episode,e.title,e.genre,e.summary,e.cover,e.media,'episode' AS kind,s.name AS series FROM episodes e JOIN series s ON e.series_id=s.id WHERE s.id=? AND e.episode>? ORDER BY e.episode LIMIT 26`).bind(+series2, +after).all();
        return json({ films: results2.slice(0, 25), next: results2.length > 25 ? results2[24].id : null, genres });
      }
      if (url.searchParams.get("grouped") === "1") {
        const { results: results2 } = await Db.prepare(`SELECT * FROM (
          SELECT id*2 AS id,title,genre,summary,cover,media,'film' kind,NULL series_id FROM films WHERE id>(?/2) AND (?='' OR genre=?) AND instr(lower(title),lower(?))>0
          UNION ALL
          SELECT s.id*2-1,s.name,e.genre,e.summary,e.cover,NULL,'series',s.id FROM series s JOIN episodes e ON e.id=(SELECT id FROM episodes WHERE series_id=s.id ORDER BY episode LIMIT 1)
          WHERE s.id>((?+1)/2) AND EXISTS (SELECT 1 FROM episodes x WHERE x.series_id=s.id AND (?='' OR x.genre=?) AND (instr(lower(s.name),lower(?))>0 OR instr(lower(x.title),lower(?))>0))
        ) ORDER BY id LIMIT 26`).bind(+after, genre, genre, q, +after, genre, genre, q, q).all();
        return json({ films: results2.slice(0, 25), next: results2.length > 25 ? results2[24].id : null, genres });
      }
      const { results } = await Db.prepare(`SELECT * FROM (
        SELECT id*2 AS id,title,genre,summary,cover,media,'film' AS kind,NULL AS series,NULL AS episode FROM films WHERE id>(?/2)
        UNION ALL
        SELECT e.id*2-1,e.title,e.genre,e.summary,e.cover,e.media,'episode',s.name,e.episode FROM episodes e JOIN series s ON s.id=e.series_id WHERE e.id>((?+1)/2)
        ) WHERE (?='' OR genre=?) AND (instr(lower(title),lower(?))>0 OR instr(lower(coalesce(series,'')),lower(?))>0) ORDER BY id LIMIT 25`).bind(+after, +after, genre, genre, q, q).all();
      return json({ films: results, next: results.length === 25 ? results[24].id : null, genres });
    }
    if (path === "/api/coupons/check" && method === "POST") {
      const form = await fields(), code = (_k = form == null ? void 0 : form.get("code")) == null ? void 0 : _k.trim().toUpperCase();
      if (!validCode(code)) return json({ error: "invalid_code" }, 400);
      const coupon = await Db.prepare("SELECT sku,percent,expires FROM coupons WHERE code_hash=? AND expires>? AND used<max_uses").bind(await hash2(code), now).first();
      return coupon ? json({ ...coupon, redeemable: false }) : json({ error: "unavailable_code" }, 404);
    }
    return json({ error: "method_not_allowed" }, 405);
  }
  if (path !== "/" && !path.startsWith("/admin/")) return null;
  if (!automation && (!env.ADMIN_PASSWORD || env.ADMIN_PASSWORD.length < 24)) return response2("Admin is not configured", 503);
  const redirect = (headers) => response2(null, 303, { Location: "/", ...headers });
  const token = getCookie2(request, "admin");
  const active = automation || typeof token === "string" && /^[a-f0-9]{64}$/.test(token) && await Db.prepare("SELECT 1 FROM admin_sessions WHERE token_hash=? AND expires>?").bind(await hash2(token), now).first();
  if (path === "/admin/catalog" || path.startsWith("/admin/catalog/")) {
    if (!active) return response2("Unauthorized", 401);
    if (!automation && method === "POST" && request.headers.get("Origin") !== url.origin) return response2("Forbidden", 403);
    return catalogAdmin(request, url, Db, { html, response: response2, escape, fields, genres, secureUrl });
  }
  if (method === "POST") {
    if (!automation && request.headers.get("Origin") !== url.origin) return response2("Forbidden", 403);
    const data = await fields();
    if (!data) return response2("Invalid form", 400);
    if (path === "/admin/login") {
      if (active) return redirect();
      const ip = request.headers.get("CF-Connecting-IP");
      if (!ip) return response2("Unavailable", 503);
      const key = await hash2(`${env.ADMIN_PASSWORD}:${ip}`);
      const limit = await Db.prepare(`INSERT INTO admin_attempts VALUES (?,1,?) ON CONFLICT(ip_hash) DO UPDATE SET tries=CASE WHEN expires<=? THEN 1 ELSE tries+1 END,expires=CASE WHEN expires<=? OR tries=4 THEN excluded.expires ELSE expires END WHERE expires<=? OR tries<5 RETURNING tries`).bind(key, now + 1800, now, now, now).first();
      if (!limit) return response2("Try again later", 429, { "Retry-After": "1800" });
      if (!constantMatch(await hash2((_l = data.get("password")) != null ? _l : ""), await hash2(env.ADMIN_PASSWORD))) {
        return response2("Invalid credentials", 401);
      }
      const fresh = random2();
      await Db.batch([Db.prepare("DELETE FROM admin_sessions WHERE expires<=?").bind(now), Db.prepare("DELETE FROM admin_attempts WHERE ip_hash=? OR expires<=?").bind(key, now), Db.prepare("INSERT INTO admin_sessions VALUES (?,?)").bind(await hash2(fresh), now + 1800)]);
      return redirect({ "Set-Cookie": cookie2("admin", fresh, 1800) });
    }
    if (!active) return response2("Unauthorized", 401);
    if (path === "/admin/logout") {
      await Db.prepare("DELETE FROM admin_sessions WHERE token_hash=?").bind(await hash2(token)).run();
      return redirect({ "Set-Cookie": cookie2("admin", "", 0) });
    }
    if (path === "/admin/update") {
      const build = data.get("build"), label = build;
      if (!numeric(build, 0, 2147483647)) return response2("Invalid version", 400);
      await Db.prepare("INSERT INTO release_policy VALUES (1,?,?) ON CONFLICT(id) DO UPDATE SET min_build=excluded.min_build,label=excluded.label").bind(+build, label).run();
    } else if (path === "/admin/coupon") {
      const code = (_m = data.get("code")) == null ? void 0 : _m.trim().toUpperCase(), sku = data.get("sku"), percent = 100, uses = data.get("uses"), hours = data.get("hours");
      if (!validCode(code) || !products.includes(sku) || !numeric(uses, 1, 1e5) || !numeric(hours, 1, 8760)) return response2("Invalid coupon", 400);
      const result = await Db.prepare("INSERT INTO coupons (code_hash,hint,sku,percent,max_uses,expires) VALUES (?,?,?,?,?,?) ON CONFLICT(code_hash) DO NOTHING").bind(await hash2(code), code.slice(-4), sku, +percent, +uses, now + 3600 * +hours).run();
      if (!result.meta.changes) return response2("Code already exists", 409);
    } else if (path === "/admin/coupon/delete") {
      const key = data.get("key");
      if (!/^[a-f0-9]{64}$/.test(key != null ? key : "")) return response2("Invalid code", 400);
      await Db.prepare("DELETE FROM coupons WHERE code_hash=?").bind(key).run();
    } else if (path === "/admin/film") {
      const title = (_n = data.get("title")) == null ? void 0 : _n.trim(), summary = (_o = data.get("summary")) == null ? void 0 : _o.trim(), genre = data.get("genre"), cover = data.get("cover"), media = data.get("media");
      if (!title || title.length > 160 || !summary || summary.length > 2e3 || !genres.includes(genre) || !secureUrl(cover) || !secureUrl(media)) return response2("Invalid film", 400);
      if (data.get("kind") === "episode") {
        const episode = data.get("episode"), choice = data.get("series");
        if (!numeric(episode, 1, 1e5)) return response2("Invalid episode", 400);
        let result;
        if (choice === "new") {
          const name = (_p = data.get("series_name")) == null ? void 0 : _p.trim();
          if (!name || name.length > 160) return response2("Invalid series name", 400);
          [, result] = await Db.batch([
            Db.prepare("INSERT INTO series(name) VALUES (?) ON CONFLICT(name) DO NOTHING").bind(name),
            Db.prepare("INSERT INTO episodes (series_id,episode,title,genre,summary,cover,media) SELECT id,?,?,?,?,?,? FROM series WHERE name=? ON CONFLICT(series_id,episode) DO NOTHING").bind(+episode, title, genre, summary, cover, media, name)
          ]);
        } else {
          if (!numeric(choice, 1, Number.MAX_SAFE_INTEGER)) return response2("Invalid series", 400);
          result = await Db.prepare("INSERT INTO episodes (series_id,episode,title,genre,summary,cover,media) SELECT id,?,?,?,?,?,? FROM series WHERE id=? ON CONFLICT(series_id,episode) DO NOTHING").bind(+episode, title, genre, summary, cover, media, +choice).run();
        }
        if (!result.meta.changes) return response2("Series missing or episode already exists", 409);
      } else if (data.get("kind") === "film") {
        await Db.prepare("INSERT INTO films (title,genre,summary,cover,media) VALUES (?,?,?,?,?)").bind(title, genre, summary, cover, media).run();
      } else return response2("Invalid content type", 400);
    } else return response2("Not found", 404);
    return redirect();
  }
  if (method !== "GET" || path !== "/") return response2("Not found", 404);
  if (!active) return html("<form method=post action=/admin/login><label>\u0631\u0645\u0632 \u0645\u062F\u06CC\u0631\u06CC\u062A <input type=password name=password required autocomplete=current-password></label><button>\u0648\u0631\u0648\u062F</button></form>");
  const current = await policy();
  const { results: coupons } = await Db.prepare("SELECT * FROM coupons ORDER BY expires DESC LIMIT 100").all();
  const episodeMode = url.searchParams.get("mode") === "episode";
  const newSeries = episodeMode && url.searchParams.get("series") === "new";
  const { results: series } = episodeMode ? await Db.prepare("SELECT id,name FROM series ORDER BY name").all() : { results: [] };
  return html(`<form method=post action=/admin/logout><button>\u062E\u0631\u0648\u062C</button></form>
  <form method=post action=/admin/update><h2>\u0622\u067E\u062F\u06CC\u062A</h2><label>\u0646\u0633\u062E\u0647\u0654 \u0645\u062C\u0627\u0632 (versionCode\u061B \u0635\u0641\u0631 \u06CC\u0639\u0646\u06CC \u063A\u06CC\u0631\u0641\u0639\u0627\u0644) <input name=build type=number min=0 value="${(_q = current == null ? void 0 : current.min_build) != null ? _q : 0}" required></label><button>\u0630\u062E\u06CC\u0631\u0647</button></form>
  <form method=post action=/admin/coupon><h2>\u062A\u062E\u0641\u06CC\u0641\u200C\u0647\u0627</h2><select name=sku>${options(products)}</select><input name=code placeholder="\u06A9\u062F" required><p>\u0647\u062F\u06CC\u0647\u0654 \u0627\u0634\u062A\u0631\u0627\u06A9 \u06A9\u0627\u0645\u0644\u060C \u0628\u062F\u0648\u0646 \u067E\u0631\u062F\u0627\u062E\u062A</p><input name=uses type=number min=1 placeholder="\u062A\u0639\u062F\u0627\u062F \u0627\u0633\u062A\u0641\u0627\u062F\u0647" required><input name=hours type=number min=1 placeholder="\u0627\u0639\u062A\u0628\u0627\u0631 \u0628\u0647 \u0633\u0627\u0639\u062A" required><button>\u0627\u0641\u0632\u0648\u062F\u0646</button></form>
  ${coupons.map((c) => `<form method=post action=/admin/coupon/delete>\u2026${escape(c.hint)} \xB7 ${escape(c.sku)} \xB7 ${c.percent}% \xB7 ${c.used}/${c.max_uses} \xB7 ${new Date(c.expires * 1e3).toISOString()}<input type=hidden name=key value="${escape(c.code_hash)}"><button>\u062D\u0630\u0641</button></form>`).join("")}
  <section><h2>\u0641\u06CC\u0644\u0645 \u0648 \u0633\u0631\u06CC\u0627\u0644</h2><p><a href="/admin/catalog">\u062C\u0633\u062A\u200C\u0648\u062C\u0648\u060C \u0648\u06CC\u0631\u0627\u06CC\u0634 \u0648 \u062D\u0630\u0641 \u0641\u06CC\u0644\u0645 \u0648 \u0633\u0631\u06CC\u0627\u0644</a></p><a href="/">\u0641\u06CC\u0644\u0645</a> \xB7 <a href="/?mode=episode">\u0642\u0633\u0645\u062A \u0633\u0631\u06CC\u0627\u0644</a>${episodeMode ? ' \xB7 <a href="/?mode=episode&amp;series=new">\u0633\u0631\u06CC\u0627\u0644 \u062C\u062F\u06CC\u062F</a>' : ""}</section>
  <form method=post action=/admin/film><input type=hidden name=kind value="${episodeMode ? "episode" : "film"}">
  ${episodeMode ? `<label>\u0633\u0631\u06CC\u0627\u0644 ${newSeries ? '<input type=hidden name=series value=new><input name=series_name placeholder="\u0646\u0627\u0645 \u0633\u0631\u06CC\u0627\u0644 \u062C\u062F\u06CC\u062F" required>' : `<select name=series required><option value="">\u0627\u0646\u062A\u062E\u0627\u0628 \u0633\u0631\u06CC\u0627\u0644</option>${series.map((s) => `<option value="${s.id}">${escape(s.name)}</option>`).join("")}</select>`}</label><label>\u0634\u0645\u0627\u0631\u0647\u0654 \u0642\u0633\u0645\u062A <input name=episode type=number min=1 required></label>` : ""}<input name=title placeholder="\u0639\u0646\u0648\u0627\u0646" required><select name=genre>${options(genres)}</select><textarea name=summary placeholder="\u062E\u0644\u0627\u0635\u0647" required></textarea><input type=url name=cover placeholder="\u0644\u06CC\u0646\u06A9 HTTPS \u06A9\u0627\u0648\u0631" required><input type=url name=media placeholder="\u0644\u06CC\u0646\u06A9 HTTPS \u0641\u06CC\u0644\u0645" required><button>\u0627\u0641\u0632\u0648\u062F\u0646</button></form>`);
}

// worker-source.mjs
var keys = createRemoteJWKSet(new URL("https://www.googleapis.com/oauth2/v3/certs"));
var random = () => Array.from(crypto.getRandomValues(new Uint8Array(32)), (b) => b.toString(16).padStart(2, "0")).join("");
var hash = async (value) => Array.from(new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value))), (b) => b.toString(16).padStart(2, "0")).join("");
var cookie = (name, value, age) => `__Host-${name}=${value}; Path=/; Secure; HttpOnly; SameSite=Lax; Max-Age=${age}`;
var getCookie = (request, name) => {
  var _a3;
  return (_a3 = (request.headers.get("Cookie") || "").split(";").map((x) => x.trim()).find((x) => x.startsWith(`__Host-${name}=`))) == null ? void 0 : _a3.split("=")[1];
};
var response = (body, status = 200, headers = {}) => new Response(body, { status, headers: {
  "Cache-Control": "no-store",
  "Referrer-Policy": "no-referrer",
  "X-Content-Type-Options": "nosniff",
  "Content-Security-Policy": "default-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'",
  ...headers
} });
var validToken = (value) => typeof value === "string" && /^[a-f0-9]{64}$/.test(value);
var worker_source_default = {
  async fetch(request, env) {
    var _a3;
    try {
      const url = new URL(request.url);
      if (request.method === "GET" && url.pathname === "/health") return response("ok");
      const origin = new URL(env.PUBLIC_ORIGIN).origin;
      if (url.origin !== origin) return response("Wrong origin", 400);
      const managed = await control(request, env, url, { hash, random, cookie, getCookie, response });
      if (managed) return managed;
      if (request.method === "POST" && url.pathname === "/api/purchases/verify") {
        return response(
          JSON.stringify({ error: "purchase_verification_not_configured" }),
          503,
          { "Content-Type": "application/json; charset=utf-8" }
        );
      }
      if (request.method === "POST" && url.pathname === "/api/session/revoke") {
        const match = /^Bearer ([a-f0-9]{64})$/.exec(request.headers.get("Authorization") || "");
        if (!match) return response("Unauthorized", 401);
        await env.DB.prepare("DELETE FROM sessions WHERE session_hash = ?").bind(await hash(match[1])).run();
        return response(null, 204);
      }
      if (request.method === "GET" && url.pathname === "/api/session") {
        const match = /^Bearer ([a-f0-9]{64})$/.exec(request.headers.get("Authorization") || "");
        if (!match) return response("Unauthorized", 401);
        const active = await env.DB.prepare("SELECT 1 FROM sessions WHERE session_hash = ? AND expires > ?").bind(await hash(match[1]), Math.floor(Date.now() / 1e3)).first();
        return response(active ? "ok" : "Unauthorized", active ? 200 : 401);
      }
      if (request.method === "POST" && url.pathname === "/api/auth/android/exchange") {
        const reader = (_a3 = request.body) == null ? void 0 : _a3.getReader();
        if (!reader) return response("Invalid request", 400);
        let body = "", bytes = 0;
        while (true) {
          const { done, value } = await reader.read();
          if (done) break;
          if ((bytes += value.length) > 512) {
            await reader.cancel();
            return response("Request too large", 413);
          }
          body += new TextDecoder().decode(value);
        }
        let input;
        try {
          input = JSON.parse(body);
        } catch {
          return response("Invalid request", 400);
        }
        if (!validToken(input == null ? void 0 : input.verifier) || input.code !== null && !validToken(input.code)) return response("Invalid request", 400);
        const now = Math.floor(Date.now() / 1e3);
        const challenge = await hash(input.verifier);
        const row = input.code === null ? await env.DB.prepare("DELETE FROM android_codes WHERE code_hash = (SELECT code_hash FROM android_codes WHERE challenge = ? AND expires > ? ORDER BY expires DESC LIMIT 1) RETURNING google_sub").bind(challenge, now).first() : await env.DB.prepare("DELETE FROM android_codes WHERE code_hash = ? AND challenge = ? AND expires > ? RETURNING google_sub").bind(await hash(input.code), challenge, now).first();
        if (!row) return response(input.code === null ? null : "Invalid or expired code", input.code === null ? 204 : 401);
        const session = random();
        await env.DB.prepare("INSERT INTO sessions VALUES (?, ?, ?)").bind(await hash(session), row.google_sub, now + 604800).run();
        return response(JSON.stringify({ session }), 200, { "Content-Type": "application/json" });
      }
      const callback = `${origin}/auth/google/callback`;
      if (request.method === "GET" && url.pathname === "/auth/google") {
        const android = url.searchParams.get("android_challenge");
        if (android !== null && !validToken(android)) return response("Invalid challenge", 400);
        const state = random(), nonce = random(), verifier = random();
        const challenge = btoa(String.fromCharCode(...new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(verifier))))).replaceAll("+", "-").replaceAll("/", "_").replace(/=+$/, "");
        const now = Math.floor(Date.now() / 1e3);
        await env.DB.batch([
          env.DB.prepare("DELETE FROM oauth_attempts WHERE expires <= ?").bind(now),
          env.DB.prepare("INSERT INTO oauth_attempts VALUES (?, ?, ?, ?)").bind(await hash(state), nonce, verifier, now + 600)
        ]);
        if (android) await env.DB.batch([
          env.DB.prepare("DELETE FROM android_oauth WHERE expires <= ?").bind(now),
          env.DB.prepare("INSERT INTO android_oauth VALUES (?, ?, ?)").bind(await hash(state), android, now + 600)
        ]);
        const google = new URL("https://accounts.google.com/o/oauth2/v2/auth");
        google.search = new URLSearchParams({
          client_id: env.GOOGLE_CLIENT_ID,
          redirect_uri: callback,
          response_type: "code",
          scope: "openid",
          state,
          nonce,
          code_challenge: challenge,
          code_challenge_method: "S256"
        }).toString();
        return response(null, 302, { Location: google.href, "Set-Cookie": cookie("oauth", state, 600) });
      }
      if (request.method === "GET" && url.pathname === "/auth/google/callback") {
        const state = url.searchParams.get("state"), code = url.searchParams.get("code");
        if (!validToken(state) || state !== getCookie(request, "oauth") || !code || code.length > 4096) return response("Sign-in canceled or invalid. Start again.", 400);
        const now = Math.floor(Date.now() / 1e3);
        const attempt = await env.DB.prepare("DELETE FROM oauth_attempts WHERE state_hash = ? AND expires > ? RETURNING nonce, verifier").bind(await hash(state), now).first();
        if (!attempt) return response("Sign-in expired. Start again.", 400);
        const exchange = await fetch("https://oauth2.googleapis.com/token", {
          method: "POST",
          body: new URLSearchParams({
            code,
            code_verifier: attempt.verifier,
            client_id: env.GOOGLE_CLIENT_ID,
            client_secret: env.GOOGLE_CLIENT_SECRET,
            grant_type: "authorization_code",
            redirect_uri: callback
          })
        });
        if (!exchange.ok) return response("Google sign-in failed. Start again.", 502);
        const { id_token: token } = await exchange.json();
        let claims;
        try {
          ({ payload: claims } = await jwtVerify(token, keys, {
            issuer: ["https://accounts.google.com", "accounts.google.com"],
            audience: env.GOOGLE_CLIENT_ID,
            algorithms: ["RS256"],
            requiredClaims: ["exp", "iat", "sub", "nonce"],
            maxTokenAge: "10 minutes"
          }));
        } catch {
          return response("Google identity could not be verified.", 401);
        }
        if (claims.nonce !== attempt.nonce || typeof claims.sub !== "string" || !claims.sub || claims.sub.length > 255 || claims.azp && claims.azp !== env.GOOGLE_CLIENT_ID) return response("Invalid identity", 401);
        const session = random();
        await env.DB.batch([
          env.DB.prepare("INSERT INTO accounts (google_sub, created) VALUES (?, ?) ON CONFLICT DO NOTHING").bind(claims.sub, now),
          env.DB.prepare("DELETE FROM sessions WHERE expires <= ?").bind(now),
          env.DB.prepare("INSERT INTO sessions VALUES (?, ?, ?)").bind(await hash(session), claims.sub, now + 86400 * 7)
        ]);
        const app = await env.DB.prepare("DELETE FROM android_oauth WHERE state_hash = ? AND expires > ? RETURNING challenge").bind(await hash(state), now).first();
        if (app) {
          const code2 = random();
          await env.DB.batch([
            env.DB.prepare("DELETE FROM android_codes WHERE expires <= ? OR challenge = ?").bind(now, app.challenge),
            env.DB.prepare("INSERT INTO android_codes VALUES (?, ?, ?, ?)").bind(await hash(code2), app.challenge, claims.sub, now + 120)
          ]);
          const handoff = `vodub-auth://login/return?code=${code2}`;
          return response(
            `<meta charset=utf-8><meta name=viewport content="width=device-width"><meta http-equiv=refresh content="0;url=${handoff}"><title>Sign-in complete</title><p>Sign-in complete. If the app does not open, use the link or return to it manually.</p><a href="${handoff}">Return to app</a>`,
            200,
            { "Content-Type": "text/html; charset=utf-8", "Set-Cookie": cookie("oauth", "", 0) }
          );
        }
        const result = response(null, 303, { Location: "/account" });
        result.headers.append("Set-Cookie", cookie("oauth", "", 0));
        result.headers.append("Set-Cookie", cookie("session", session, 86400 * 7));
        return result;
      }
      if (request.method === "GET" && url.pathname === "/account") {
        const session = getCookie(request, "session");
        if (!validToken(session)) return response("Not signed in", 401);
        const row = await env.DB.prepare("SELECT 1 AS active FROM sessions WHERE session_hash = ? AND expires > ?").bind(await hash(session), Math.floor(Date.now() / 1e3)).first();
        if (!row) return response("Session expired", 401);
        return response("<!doctype html><meta charset=utf-8><title>VoDub</title><h1>Signed in to VoDub</h1><form method=post action=/logout><button>Sign out</button></form>", 200, { "Content-Type": "text/html; charset=utf-8" });
      }
      if (request.method === "POST" && url.pathname === "/logout") {
        if (request.headers.get("Origin") !== origin) return response("Wrong origin", 403);
        const session = getCookie(request, "session");
        if (validToken(session)) await env.DB.prepare("DELETE FROM sessions WHERE session_hash = ?").bind(await hash(session)).run();
        return response("Signed out", 200, { "Set-Cookie": cookie("session", "", 0) });
      }
      return response("Not found", 404);
    } catch {
      return response("Service temporarily unavailable", 503);
    }
  }
};
export {
  worker_source_default as default
};
